package com.muyulu.aijavainterviewer.controller;

import com.muyulu.aijavainterviewer.assistant.InterViewAssistant;
import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.common.annotation.RequireLogin;
import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import com.muyulu.aijavainterviewer.mapper.InterviewMessageMapper;
import com.muyulu.aijavainterviewer.mapper.InterviewReportMapper;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.service.InterviewChatService;
import com.muyulu.aijavainterviewer.service.PromptConfigService;
import com.muyulu.aijavainterviewer.common.annotation.RateLimit;
import com.muyulu.aijavainterviewer.service.RagService;
import com.muyulu.aijavainterviewer.service.TokenLimitService;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端接口（最小真实版）：所有数字来自真实表/真实探测，无示例数据。
 * token/费用/成功率等来自 ai_call_log 埋点，埋点上线前无历史，接口如实返回空/零并带起始时间。
 */
@lombok.extern.slf4j.Slf4j
@RestController
@RequestMapping("/admin")
public class AdminController {
    @Resource private UserService userService;
    @Resource private InterviewChatService interviewChatService;
    @Resource private InterviewReportMapper interviewReportMapper;
    @Resource private InterviewMessageMapper interviewMessageMapper;
    @Resource private JdbcTemplate jdbcTemplate;
    @Resource private PromptConfigService promptConfigService;
    @Resource private RagService ragService;
    @Resource private InterViewAssistant interViewAssistant;
    @Resource private TokenLimitService tokenLimitService;
    @Autowired private StringRedisTemplate redisTemplate;

    @Value("${spring.ai.dashscope.api-key:}")
    private String dashScopeApiKey;

    @Value("${resume.storage-dir:./data/resumes}")
    private String resumeStorageDir;

    private User requireAdmin(HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        if (!"ADMIN".equals(u.getRole())) throw new ResumeException(40301, "需要管理员权限");
        return u;
    }

    // ---------- 首页 ----------
    @GetMapping("/stats") @RequireLogin
    public Result<?> stats(HttpServletRequest request) {
        requireAdmin(request);
        Map<String, Object> m = new HashMap<>();
        m.put("userCount", userService.count());
        m.put("interviewCount", interviewChatService.count());
        m.put("reportCount", interviewReportMapper.selectCount(null));
        m.put("messageCount", interviewMessageMapper.selectCount(null));
        m.put("resumeCount", jdbcTemplate.queryForObject("select count(*) from resumes", Long.class));
        m.put("usersWithResume", jdbcTemplate.queryForObject("select count(distinct user_id) from resumes where user_id is not null", Long.class));
        m.put("finishedCount", jdbcTemplate.queryForObject("select count(*) from interview_chat where status='FINISHED'", Long.class));
        m.put("documentCount", documentFiles().size());
        m.put("chunkCount", chunkCount());
        return Result.success(m);
    }

    // AI 健康真调缓存：60 秒内复用上次结果防频繁刷新烧 token，force=true 强制真调。
    private volatile Map<String, Object> aiHealthCache;
    private volatile long aiHealthCacheAt;

    /** 健康红绿灯：真实探测 DB/Redis/向量库/AI 接口（最小真实调用）/文件存储，带耗时。 */
    @GetMapping("/health") @RequireLogin
    @RateLimit(name = "admin_health", capacity = 10, rate = 1, limitType = RateLimit.LimitType.USER, message = "健康检测过于频繁，请稍后再试")
    public Result<?> health(HttpServletRequest request,
                            @RequestParam(defaultValue = "false") boolean force) {
        User admin = requireAdmin(request);
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(probe("数据库 PostgreSQL", () -> jdbcTemplate.queryForObject("select 1", Integer.class), 500));
        items.add(probe("Redis 缓存", () -> {
            var conn = redisTemplate.getConnectionFactory().getConnection();
            try { return conn.ping(); } finally { conn.close(); }
        }, 500));
        items.add(probe("向量库 pgvector", () -> {
            Long n = chunkCount();
            if (n == null || n == 0) throw new IllegalStateException("向量库为空");
            return n + " 段";
        }, 1000));
        items.add(aiHealth(admin, force));
        items.add(probe("文件存储", () -> {
            java.nio.file.Path dir = java.nio.file.Paths.get(resumeStorageDir).toAbsolutePath().normalize();
            java.nio.file.Files.createDirectories(dir);
            if (!java.nio.file.Files.isWritable(dir)) throw new IllegalStateException("简历存储目录不可写");
            return "简历原件与导出文件";
        }, 500));
        return Result.success(items);
    }

    /** AI 接口真调：最小 chat（只回复 ok），埋点 scene=health_check；60 秒缓存，force 绕过。 */
    private Map<String, Object> aiHealth(User admin, boolean force) {
        long now = System.currentTimeMillis();
        Map<String, Object> cached = aiHealthCache;
        if (!force && cached != null && now - aiHealthCacheAt < 60_000) {
            Map<String, Object> copy = new LinkedHashMap<>(cached);
            copy.put("cached", true);
            return copy;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", "AI 接口（通义千问）");
        boolean configured = dashScopeApiKey != null && !dashScopeApiKey.isBlank() && !"change-me".equals(dashScopeApiKey);
        if (!configured) {
            m.put("state", "故障");
            m.put("detail", "密钥未配置");
            m.put("durationMs", null);
            return m;
        }
        long start = System.currentTimeMillis();
        try {
            String reply = java.util.concurrent.CompletableFuture
                    .supplyAsync(() -> interViewAssistant.chatOnce("health_check", admin.getId(), "只回复ok", "ping"))
                    .get(15, java.util.concurrent.TimeUnit.SECONDS);
            long ms = System.currentTimeMillis() - start;
            if (reply == null || reply.isBlank()) throw new IllegalStateException("AI 返回为空");
            m.put("state", ms > 5000 ? "缓慢" : "正常");
            m.put("durationMs", ms);
            m.put("detail", "通义千问真实调用成功");
        } catch (Exception e) {
            Throwable cause = e instanceof java.util.concurrent.ExecutionException && e.getCause() != null ? e.getCause() : e;
            m.put("state", "故障");
            m.put("durationMs", System.currentTimeMillis() - start);
            String msg = cause instanceof java.util.concurrent.TimeoutException
                    ? "真实调用超时（15秒）"
                    : (cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
            m.put("detail", msg.length() > 200 ? msg.substring(0, 200) : msg);
        }
        aiHealthCache = m;
        aiHealthCacheAt = System.currentTimeMillis();
        return m;
    }

    private interface Probe { Object run() throws Exception; }

    private Map<String, Object> probe(String name, Probe p, long slowMs) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        long start = System.currentTimeMillis();
        try {
            Object detail = p.run();
            long ms = System.currentTimeMillis() - start;
            m.put("state", ms > slowMs ? "缓慢" : "正常");
            m.put("durationMs", ms);
            m.put("detail", detail == null ? "" : String.valueOf(detail));
        } catch (Exception e) {
            m.put("state", "故障");
            m.put("durationMs", System.currentTimeMillis() - start);
            m.put("detail", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        return m;
    }

    private Long chunkCount() {
        try {
            return jdbcTemplate.queryForObject("select count(*) from vector_store", Long.class);
        } catch (Exception e) {
            return null;
        }
    }

    /** 需要处理清单（真实部分）：简历解析失败带原因。 */
    @GetMapping("/todo") @RequireLogin
    public Result<?> todo(HttpServletRequest request) {
        requireAdmin(request);
        List<Map<String, Object>> failed = jdbcTemplate.queryForList(
                "select r.id, r.original_filename as filename, r.parse_error as error, r.create_time as time, u.username "
                        + "from resumes r left join users u on u.id=r.user_id "
                        + "where r.parse_status='FAILED' order by r.id desc limit 20");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("parseFailed", failed);
        return Result.success(m);
    }

    /** AI 调用统计（埋点）：无数据时如实返回 0 与起始时间，前端显示空状态。 */
    @GetMapping("/ai-usage") @RequireLogin
    public Result<?> aiUsage(HttpServletRequest request) {
        requireAdmin(request);
        Map<String, Object> m = new LinkedHashMap<>();
        try {
            Map<String, Object> today = jdbcTemplate.queryForMap(
                    "select count(*) as calls, coalesce(sum(total_tokens),0) as tokens, "
                            + "coalesce(avg(duration_ms),0) as avg_ms, "
                            + "sum(case when success then 1 else 0 end) as ok "
                            + "from ai_call_log where created_time >= current_date");
            m.put("todayCalls", today.get("calls"));
            m.put("todayTokens", today.get("tokens"));
            m.put("todayAvgMs", Math.round(((Number) today.get("avg_ms")).doubleValue()));
            long calls = ((Number) today.get("calls")).longValue();
            long ok = today.get("ok") == null ? 0 : ((Number) today.get("ok")).longValue();
            m.put("todaySuccessRate", calls == 0 ? null : Math.round(ok * 1000.0 / calls) / 10.0);
            m.put("byScene", jdbcTemplate.queryForList(
                    "select scene, count(*) as calls, coalesce(sum(total_tokens),0) as tokens from ai_call_log "
                            + "where created_time >= current_date group by scene order by calls desc"));
            m.put("last7Days", jdbcTemplate.queryForList(
                    "select to_char(created_time,'MM-DD') as day, count(*) as calls, coalesce(sum(total_tokens),0) as tokens "
                            + "from ai_call_log where created_time >= current_date - interval '6 days' "
                            + "group by day order by day"));
            Map<String, Object> yesterday = jdbcTemplate.queryForMap(
                    "select count(*) as calls, coalesce(sum(total_tokens),0) as tokens, coalesce(avg(duration_ms),0) as avg_ms "
                            + "from ai_call_log where created_time >= current_date - interval '1 day' and created_time < current_date");
            m.put("yesterdayCalls", yesterday.get("calls"));
            m.put("yesterdayTokens", yesterday.get("tokens"));
            m.put("yesterdayAvgMs", Math.round(((Number) yesterday.get("avg_ms")).doubleValue()));
            m.put("todayFailed", calls - ok);
            m.put("heavyUsers", jdbcTemplate.queryForList(
                    "select u.username, count(*) as calls, coalesce(sum(a.total_tokens),0) as tokens "
                            + "from ai_call_log a left join users u on u.id=a.user_id "
                            + "where a.created_time >= current_date group by u.username having count(*) > 200 order by calls desc"));
            m.put("since", jdbcTemplate.queryForObject("select min(created_time) from ai_call_log", Object.class));
            m.put("totalCalls", jdbcTemplate.queryForObject("select count(*) from ai_call_log", Long.class));
            m.put("dailyTokenLimit", tokenLimitService.dailyLimit());
            m.put("resumeAnalysisUnknownTokens", jdbcTemplate.queryForObject(
                    "select count(*) from ai_call_log where scene='resume_analysis' and total_tokens is null and created_time >= current_date", Long.class));
        } catch (Exception e) {
            m.put("todayCalls", 0); m.put("todayTokens", 0); m.put("todayAvgMs", null);
            m.put("todaySuccessRate", null); m.put("byScene", List.of()); m.put("last7Days", List.of());
            m.put("since", null); m.put("totalCalls", 0);
        }
        return Result.success(m);
    }

    /** 全站每日 token 上限设置（0=不限），存 prompt_config，保存即生效。 */
    @PutMapping("/token-limit") @RequireLogin
    public Result<?> setTokenLimit(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        Object v = body == null ? null : body.get("dailyLimit");
        long limit;
        try { limit = v instanceof Number ? ((Number) v).longValue() : Long.parseLong(String.valueOf(v)); }
        catch (Exception e) { throw new ResumeException(40001, "每日上限需为非负整数（0 表示不限）"); }
        if (limit < 0 || limit > 100_000_000L) throw new ResumeException(40001, "每日上限需在 0 到 1 亿之间");
        promptConfigService.save(PromptConfigService.KEY_TOKEN_LIMIT, "{\"dailyLimit\":" + limit + "}", me.getUsername());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dailyTokenLimit", limit);
        m.put("todayTokens", tokenLimitService.todayTokens());
        return Result.success(limit == 0 ? "已设为不限" : "每日上限已保存", m);
    }

    @GetMapping("/records") @RequireLogin
    public Result<?> records(HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(jdbcTemplate.queryForList(
          "select c.chat_id as id, u.username, c.interview_type as type, c.status, c.message_count as messages, c.created_time as time, r.overall_score as score from interview_chat c left join users u on u.id=c.user_id left join interview_report r on r.chat_id=c.chat_id order by c.chat_id desc limit 50"));
    }

    // ---------- 用户管理 ----------
    @GetMapping("/users") @RequireLogin
    public Result<?> users(HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(jdbcTemplate.queryForList(
                "select u.id, u.username, u.useraccount as \"userAccount\", coalesce(u.role,'USER') as role, "
                        + "coalesce(u.status,'ENABLED') as status, (u.resume_id is not null) as \"hasResume\", "
                        + "(select count(*) from interview_chat c where c.user_id=u.id) as \"interviewCount\", "
                        + "(select count(*) from interview_message m join interview_chat c2 on c2.chat_id=m.chat_id where c2.user_id=u.id) as \"messageCount\", "
                        + "(select count(*) from ai_call_log a where a.user_id=u.id and a.created_time >= current_date) as \"todayAiCalls\", "
                        + "(select coalesce(sum(a2.total_tokens),0) from ai_call_log a2 where a2.user_id=u.id and a2.created_time >= current_date) as \"todayTokens\" "
                        + "from users u order by u.id"));
    }

    /** 管理员创建用户：账号/昵称唯一，密码 BCrypt 存储，角色仅 USER/ADMIN。 */
    @PostMapping("/users") @RequireLogin
    public Result<?> createUser(@RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        requireAdmin(request);
        Map<String, String> in = validateNewUser(body);
        Long accountCount = jdbcTemplate.queryForObject(
                "select count(*) from users where useraccount=?", Long.class, in.get("userAccount"));
        if (accountCount != null && accountCount > 0) throw new ResumeException(40002, "账号已存在，请换一个");
        Long nameCount = jdbcTemplate.queryForObject(
                "select count(*) from users where username=?", Long.class, in.get("username"));
        if (nameCount != null && nameCount > 0) throw new ResumeException(40002, "昵称已存在，请换一个");
        User user = new User();
        user.setUsername(in.get("username"));
        user.setUserAccount(in.get("userAccount"));
        user.setPassword(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(in.get("password")));
        user.setRole(in.get("role"));
        user.setStatus("ENABLED");
        try {
            userService.save(user);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new ResumeException(40002, "账号或昵称已存在，请换一个");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("userAccount", user.getUserAccount());
        m.put("role", user.getRole());
        return Result.success(m);
    }

    static Map<String, String> validateNewUser(Map<String, String> body) {
        if (body == null) throw new ResumeException(40001, "请填写昵称、账号和初始密码");
        String username = body.get("username") == null ? "" : body.get("username").trim();
        String userAccount = body.get("userAccount") == null ? "" : body.get("userAccount").trim();
        String password = body.get("password") == null ? "" : body.get("password");
        if (username.isEmpty()) throw new ResumeException(40001, "请填写昵称");
        if (userAccount.isEmpty()) throw new ResumeException(40001, "请填写账号");
        if (password.length() < 8 || password.length() > 64
                || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResumeException(40001, "初始密码需为 8-64 位（UTF-8 不超过 72 字节）");
        String role = body.get("role") == null || body.get("role").isBlank() ? "USER" : body.get("role").trim();
        if (!"USER".equals(role) && !"ADMIN".equals(role))
            throw new ResumeException(40001, "角色只能是 USER 或 ADMIN");
        Map<String, String> in = new LinkedHashMap<>();
        in.put("username", username);
        in.put("userAccount", userAccount);
        in.put("password", password);
        in.put("role", role);
        return in;
    }

    @PatchMapping("/users/{id}/role") @RequireLogin
    public Result<?> setRole(@PathVariable Long id, @RequestBody(required = false) Map<String,String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String role = body == null || body.get("role") == null ? "" : body.get("role").trim();
        if (!"USER".equals(role) && !"ADMIN".equals(role))
            throw new ResumeException(40001, "角色只能是 USER 或 ADMIN");
        if (me.getId().equals(id) && !"ADMIN".equals(role)) throw new ResumeException(40302, "不能取消自己的管理员权限");
        int n = jdbcTemplate.update("update users set role=?, token_version=coalesce(token_version,0)+1 where id=?", role, id);
        if (n == 0) throw new ResumeException(40404, "用户不存在");
        return Result.success("已更新角色");
    }

    @PatchMapping("/users/{id}/status") @RequireLogin
    public Result<?> setStatus(@PathVariable Long id, @RequestBody(required = false) Map<String,String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String status = body == null || body.get("status") == null ? "" : body.get("status").trim();
        if (!"ENABLED".equals(status) && !"DISABLED".equals(status))
            throw new ResumeException(40001, "状态只能是 ENABLED 或 DISABLED");
        if (me.getId().equals(id) && "DISABLED".equals(status)) throw new ResumeException(40302, "不能禁用自己");
        int n = jdbcTemplate.update("update users set status=?, token_version=coalesce(token_version,0)+1 where id=?", status, id);
        if (n == 0) throw new ResumeException(40404, "用户不存在");
        return Result.success("DISABLED".equals(status) ? "已禁用，该用户将无法登录" : "已启用");
    }

    @DeleteMapping("/users/{id}") @RequireLogin
    public Result<?> deleteUser(@PathVariable Long id, HttpServletRequest request) {
        User me = requireAdmin(request);
        if (me.getId().equals(id)) throw new ResumeException(40302, "不能删除自己");
        int n = jdbcTemplate.update("delete from users where id=?", id);
        if (n == 0) throw new ResumeException(40404, "用户不存在");
        return Result.success("已删除用户");
    }

    @PostMapping("/users/{id}/reset-password") @RequireLogin
    public Result<?> resetPassword(@PathVariable Long id, HttpServletRequest request) {
        User admin = requireAdmin(request);
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) sb.append(alphabet.charAt(rnd.nextInt(alphabet.length())));
        String newPassword = sb.toString();
        String hash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(newPassword);
        int n = jdbcTemplate.update("update users set password=?, token_version=coalesce(token_version,0)+1 where id=?", hash, id);
        if (n == 0) throw new ResumeException(40404, "用户不存在");
        log.warn("审计: 管理员 {} 重置用户 {} 密码, ip={}", admin.getId(), id, request.getRemoteAddr());
        return Result.success("密码已重置，旧登录已失效", java.util.Map.of("newPassword", newPassword));
    }

    // ---------- 知识库管理 ----------
    private List<Map<String, Object>> documentFiles() {
        List<Map<String, Object>> docs = new ArrayList<>();
        try {
            var res = new org.springframework.core.io.support.PathMatchingResourcePatternResolver()
                    .getResources("classpath:document/**/*.md");
            for (var r : res) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", r.getFilename());
                m.put("size", r.contentLength());
                docs.add(m);
            }
        } catch (Exception ignored) {
        }
        docs.sort(Comparator.comparing(m -> String.valueOf(m.get("name"))));
        return docs;
    }

    @GetMapping("/documents") @RequireLogin
    public Result<?> documents(HttpServletRequest request) {
        requireAdmin(request);
        List<Map<String, Object>> docs = documentFiles();
        Map<String, Long> chunksBySource = new HashMap<>();
        try {
            for (Map<String, Object> row : jdbcTemplate.queryForList(
                    "select metadata->>'source' as source, count(*) as chunks from vector_store group by metadata->>'source'")) {
                if (row.get("source") != null) chunksBySource.put(String.valueOf(row.get("source")), ((Number) row.get("chunks")).longValue());
            }
        } catch (Exception ignored) {
        }
        for (Map<String, Object> d : docs) d.put("chunks", chunksBySource.get(String.valueOf(d.get("name"))));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("documents", docs);
        m.put("totalChunks", chunkCount());
        return Result.success(m);
    }

    @PostMapping("/documents/search-test") @RequireLogin
    public Result<?> searchTest(@RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        requireAdmin(request);
        String query = body == null || body.get("query") == null ? "" : body.get("query").trim();
        TokenLimitService.checkLength("测试问题", query, 500);
        if (query.isEmpty()) throw new ResumeException(40001, "请输入测试问题");
        return Result.success(ragService.searchTest(query, 5));
    }

    // ---------- 提示词配置 ----------
    @GetMapping("/prompts") @RequireLogin
    public Result<?> prompts(HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(promptConfigService.allDetails());
    }

    @PutMapping("/prompts/{key}") @RequireLogin
    public Result<?> savePrompt(@PathVariable String key, @RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String content = body == null || body.get("content") == null ? "" : body.get("content");
        if (content.isBlank()) throw new ResumeException(40001, "提示词不能为空");
        TokenLimitService.checkLength("提示词", content, 5000);
        int version = promptConfigService.save(key, content, me.getUsername());
        return Result.success("已保存为 v" + version + "，下一场面试/下次分析生效", promptConfigService.detail(key));
    }

    @GetMapping("/prompts/{key}/versions") @RequireLogin
    public Result<?> promptVersions(@PathVariable String key, HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(promptConfigService.versions(key));
    }

    @PostMapping("/prompts/{key}/rollback") @RequireLogin
    public Result<?> rollbackPrompt(@PathVariable String key, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        Object vid = body == null ? null : body.get("versionId");
        long versionId;
        try { versionId = vid instanceof Number ? ((Number) vid).longValue() : Long.parseLong(String.valueOf(vid)); }
        catch (Exception e) { throw new ResumeException(40001, "versionId 不合法"); }
        int version = promptConfigService.rollback(key, versionId, me.getUsername());
        return Result.success("已回滚并保存为 v" + version, promptConfigService.detail(key));
    }

    @PostMapping("/prompts/{key}/reset") @RequireLogin
    public Result<?> resetPrompt(@PathVariable String key, HttpServletRequest request) {
        User me = requireAdmin(request);
        int version = promptConfigService.resetDefault(key, me.getUsername());
        return Result.success("已恢复默认并保存为 v" + version, promptConfigService.detail(key));
    }

    /** 试跑一条：真调 AI 一次（限管理员），用当前编辑中的提示词生成一个示例问题。 */
    @PostMapping("/prompts/test") @RequireLogin
    @RateLimit(name = "admin_prompt_test", capacity = 10, rate = 1, limitType = RateLimit.LimitType.USER, message = "试跑过于频繁，请稍后再试")
    public Result<?> testPrompt(@RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String content = body == null || body.get("content") == null ? "" : body.get("content").trim();
        if (content.isEmpty()) throw new ResumeException(40001, "提示词为空，无法试跑");
        TokenLimitService.checkLength("提示词", content, 5000);
        String out = interViewAssistant.chatOnce("prompt_test", me.getId(), content,
                "候选人简历摘要：Java 后端，项目里用过 Spring Boot、Redis、MySQL。请按你的面试官设定提出第一个问题，只输出问题。");
        return Result.success(out.trim());
    }

    // 兼容旧接口（面试官附加要求）
    @GetMapping("/prompt") @RequireLogin
    public Result<?> getPrompt(HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(promptConfigService.get(PromptConfigService.KEY_EXTRA));
    }

    @PutMapping("/prompt") @RequireLogin
    public Result<?> saveExtraPrompt(@RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String content = body == null || body.get("content") == null ? "" : body.get("content");
        TokenLimitService.checkLength("附加要求", content, 5000);
        promptConfigService.save(PromptConfigService.KEY_EXTRA, content, me.getUsername());
        return Result.success("已保存，下一场面试生效");
    }
}

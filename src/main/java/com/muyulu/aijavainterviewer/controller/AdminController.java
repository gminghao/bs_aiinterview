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
import com.muyulu.aijavainterviewer.service.RagService;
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

    /** 健康红绿灯：真实探测 DB/Redis/向量库/AI 配置，带耗时；不真调 AI 避免烧 token。 */
    @GetMapping("/health") @RequireLogin
    public Result<?> health(HttpServletRequest request) {
        requireAdmin(request);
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
        Map<String, Object> ai = new LinkedHashMap<>();
        ai.put("name", "AI 接口（通义千问）");
        boolean configured = dashScopeApiKey != null && !dashScopeApiKey.isBlank() && !"change-me".equals(dashScopeApiKey);
        ai.put("state", configured ? "正常" : "故障");
        ai.put("detail", configured ? "密钥已配置（未真调）" : "密钥未配置");
        ai.put("durationMs", null);
        items.add(ai);
        items.add(probe("文件存储", () -> {
            java.nio.file.Path dir = java.nio.file.Paths.get(resumeStorageDir).toAbsolutePath().normalize();
            java.nio.file.Files.createDirectories(dir);
            if (!java.nio.file.Files.isWritable(dir)) throw new IllegalStateException("简历存储目录不可写");
            return "简历原件与导出文件";
        }, 500));
        return Result.success(items);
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
        } catch (Exception e) {
            m.put("todayCalls", 0); m.put("todayTokens", 0); m.put("todayAvgMs", null);
            m.put("todaySuccessRate", null); m.put("byScene", List.of()); m.put("last7Days", List.of());
            m.put("since", null); m.put("totalCalls", 0);
        }
        return Result.success(m);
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
    public Result<?> createUser(@RequestBody Map<String, String> body, HttpServletRequest request) {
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
        userService.save(user);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("userAccount", user.getUserAccount());
        m.put("role", user.getRole());
        return Result.success(m);
    }

    static Map<String, String> validateNewUser(Map<String, String> body) {
        if (body == null) throw new ResumeException(40001, "请填写昵称、账号和初始密码");
        String username = body.getOrDefault("username", "").trim();
        String userAccount = body.getOrDefault("userAccount", "").trim();
        String password = body.getOrDefault("password", "");
        if (username.isEmpty()) throw new ResumeException(40001, "请填写昵称");
        if (userAccount.isEmpty()) throw new ResumeException(40001, "请填写账号");
        if (password.length() < 6) throw new ResumeException(40001, "初始密码至少 6 位");
        Map<String, String> in = new LinkedHashMap<>();
        in.put("username", username);
        in.put("userAccount", userAccount);
        in.put("password", password);
        in.put("role", "ADMIN".equals(body.get("role")) ? "ADMIN" : "USER");
        return in;
    }

    @PatchMapping("/users/{id}/role") @RequireLogin
    public Result<?> setRole(@PathVariable Long id, @RequestBody Map<String,String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String role = "ADMIN".equals(body.get("role")) ? "ADMIN" : "USER";
        if (me.getId().equals(id) && !"ADMIN".equals(role)) throw new ResumeException(40302, "不能取消自己的管理员权限");
        jdbcTemplate.update("update users set role=? where id=?", role, id);
        return Result.success("已更新角色");
    }

    @PatchMapping("/users/{id}/status") @RequireLogin
    public Result<?> setStatus(@PathVariable Long id, @RequestBody Map<String,String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String status = "DISABLED".equals(body.get("status")) ? "DISABLED" : "ENABLED";
        if (me.getId().equals(id) && "DISABLED".equals(status)) throw new ResumeException(40302, "不能禁用自己");
        jdbcTemplate.update("update users set status=? where id=?", status, id);
        return Result.success("DISABLED".equals(status) ? "已禁用，该用户将无法登录" : "已启用");
    }

    @DeleteMapping("/users/{id}") @RequireLogin
    public Result<?> deleteUser(@PathVariable Long id, HttpServletRequest request) {
        User me = requireAdmin(request);
        if (me.getId().equals(id)) throw new ResumeException(40302, "不能删除自己");
        jdbcTemplate.update("delete from users where id=?", id);
        return Result.success("已删除用户");
    }

    @PostMapping("/users/{id}/reset-password") @RequireLogin
    public Result<?> resetPassword(@PathVariable Long id, HttpServletRequest request) {
        requireAdmin(request);
        String hash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("12345678");
        jdbcTemplate.update("update users set password=? where id=?", hash, id);
        return Result.success("密码已重置为 12345678");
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
    public Result<?> searchTest(@RequestBody Map<String, String> body, HttpServletRequest request) {
        requireAdmin(request);
        String query = body.getOrDefault("query", "").trim();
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
    public Result<?> savePrompt(@PathVariable String key, @RequestBody Map<String, String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String content = body.getOrDefault("content", "");
        if (content.isBlank()) throw new ResumeException(40001, "提示词不能为空");
        int version = promptConfigService.save(key, content, me.getUsername());
        return Result.success("已保存为 v" + version + "，下一场面试/下次分析生效", promptConfigService.detail(key));
    }

    @GetMapping("/prompts/{key}/versions") @RequireLogin
    public Result<?> promptVersions(@PathVariable String key, HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(promptConfigService.versions(key));
    }

    @PostMapping("/prompts/{key}/rollback") @RequireLogin
    public Result<?> rollbackPrompt(@PathVariable String key, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        Object vid = body.get("versionId");
        long versionId = vid instanceof Number ? ((Number) vid).longValue() : Long.parseLong(String.valueOf(vid));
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
    public Result<?> testPrompt(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        String content = body.getOrDefault("content", "").trim();
        if (content.isEmpty()) throw new ResumeException(40001, "提示词为空，无法试跑");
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
    public Result<?> saveExtraPrompt(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User me = requireAdmin(request);
        promptConfigService.save(PromptConfigService.KEY_EXTRA, body.getOrDefault("content", ""), me.getUsername());
        return Result.success("已保存，下一场面试生效");
    }
}

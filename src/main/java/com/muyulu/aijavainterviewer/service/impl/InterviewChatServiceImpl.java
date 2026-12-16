package com.muyulu.aijavainterviewer.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.muyulu.aijavainterviewer.assistant.InterViewAssistant;
import com.muyulu.aijavainterviewer.common.constant.RedisKeyConstant;
import com.muyulu.aijavainterviewer.graph.InterviewGraphState;
import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import com.muyulu.aijavainterviewer.mapper.InterviewChatMapper;
import com.muyulu.aijavainterviewer.mapper.InterviewMessageMapper;
import com.muyulu.aijavainterviewer.mapper.InterviewReportMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.util.HashMap;
import com.muyulu.aijavainterviewer.model.entity.*;
import com.muyulu.aijavainterviewer.model.vo.QuestionPoolVO;
import com.muyulu.aijavainterviewer.model.vo.QuestionVO;
import com.muyulu.aijavainterviewer.model.enums.InterviewChatEnum;
import com.muyulu.aijavainterviewer.service.InterviewChatService;
import com.muyulu.aijavainterviewer.service.InterviewGraphService;
import com.muyulu.aijavainterviewer.service.PromptConfigService;
import com.muyulu.aijavainterviewer.service.ResumeService;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class InterviewChatServiceImpl extends ServiceImpl<InterviewChatMapper, InterviewChat> implements InterviewChatService {

    @Resource
    private InterViewAssistant interViewAssistant;
    @Resource
    private UserService userService;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Resource
    private ResumeService resumeService;
    @Resource
    private InterviewGraphService interviewGraphService;
    @Resource
    private InterviewMessageMapper interviewMessageMapper;
    @Resource
    private InterviewReportMapper interviewReportMapper;
    @Resource
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Resource
    private PromptConfigService promptConfigService;
    @Resource
    private com.muyulu.aijavainterviewer.service.TokenLimitService tokenLimitService;

    private String extraPrompt() {
        try {
            String c = promptConfigService.get(PromptConfigService.KEY_EXTRA);
            return c == null || c.isBlank() ? "" : " 管理员附加要求：" + c;
        } catch (Exception e) { return ""; }
    }

    /** 面试官设定：优先读管理端配置（技术/HR/压力），无配置时用代码默认。 */
    private String configuredPersona(String t) {
        String type = normalizeType(t);
        if ("RELAY".equals(type)) return persona("RELAY");
        String key = switch (type) {
            case "HR" -> PromptConfigService.KEY_HR;
            case "PRESSURE" -> PromptConfigService.KEY_PRESSURE;
            default -> PromptConfigService.KEY_TECH;
        };
        try {
            String c = promptConfigService.get(key);
            if (c != null && !c.isBlank()) return c;
        } catch (Exception ignored) {
        }
        return persona(type);
    }

    public static String normalizeType(String t) {
        if (t == null) return "TECH";
        return switch (t.toUpperCase()) { case "HR", "PRESSURE", "RELAY" -> t.toUpperCase(); default -> "TECH"; };
    }
    public static String typeLabel(String t) {
        return switch (normalizeType(t)) { case "HR" -> "HR面"; case "PRESSURE" -> "压力面"; case "RELAY" -> "轮询制面试"; default -> "技术面"; };
    }
    public static String persona(String t) {
        return switch (normalizeType(t)) {
            case "HR" -> "本场是HR面：侧重职业规划、沟通表达、稳定性、团队协作与求职动机，少问底层技术细节。";
            case "PRESSURE" -> "本场是压力面：追问尖锐、节奏快、对含糊回答连续深挖，但保持专业、不人身攻击。";
            case "RELAY" -> "本场是轮询制面试：技术面、HR面、压力面三位面试官接力，共用同一份记录，前一轮问过的不重复问。";
            default -> "本场是技术面：侧重技术原理、项目细节与工程实践。";
        };
    }
    public static String relayRound(int answeredCount) {
        if (answeredCount < 3) return "TECH";
        if (answeredCount < 6) return "HR";
        return "PRESSURE";
    }
    private void saveMessage(Long chatId, String role, String content) {
        if (chatId == null || content == null || content.isBlank()) return;
        InterviewMessage m = new InterviewMessage();
        m.setChatId(chatId); m.setRole(role); m.setContent(content); m.setCreatedTime(LocalDateTime.now());
        interviewMessageMapper.insert(m);
        lambdaUpdate().eq(InterviewChat::getChatId, chatId)
                .setSql("message_count = coalesce(message_count,0) + 1")
                .set(InterviewChat::getUpdatedTime, LocalDateTime.now()).update();
    }
    private InterviewChat currentChat(Long userId) {
        return lambdaQuery().eq(InterviewChat::getUserId, userId)
                .eq(InterviewChat::getStatus, InterviewChatEnum.INTERVIEWING.name())
                .orderByDesc(InterviewChat::getChatId).last("limit 1").one();
    }
    static final String INTERRUPTED_MARK = "\n\n（上一条回复因切页/刷新中断，未完整显示）";
    /** 流完整结束存原文；取消/出错存已生成部分并标注中断，恢复时明确可见、不冒充完整问题。 */
    private Flux<String> persistAi(Long chatId, Flux<String> flux) {
        StringBuilder buf = new StringBuilder();
        java.util.concurrent.atomic.AtomicBoolean saved = new java.util.concurrent.atomic.AtomicBoolean(false);
        return flux.doOnNext(buf::append)
                .doOnComplete(() -> {
                    if (saved.compareAndSet(false, true)) saveMessage(chatId, "ai", buf.toString());
                })
                .doFinally(signal -> {
                    if (signal != reactor.core.publisher.SignalType.ON_COMPLETE
                            && saved.compareAndSet(false, true) && !buf.toString().isBlank())
                        saveMessage(chatId, "ai", buf.toString() + INTERRUPTED_MARK);
                });
    }
    /** 继续面试时的防重复开场指令：已有对话记录时禁止重新自我介绍/重问首题。 */
    public static String antiRepeatInstruction(boolean hasPriorAi, boolean interrupted) {
        if (!hasPriorAi) return "";
        return "【续聊约束】本场面试已经开始并问过问题，禁止重新开场白、禁止自我介绍、禁止重复已问过的首题；"
                + (interrupted ? "上一条面试官回复曾因切页中断未完整显示，不要假装它完整，也不要因此重开一场；" : "")
                + "请直接基于候选人刚才的回答点评并提出下一个问题。 ";
    }

    /** 简历内容：Redis 优先，异常/未命中回退 DB；DB 也无则抛业务异常（调用方须在落库前调用）。 */
    private String loadResumeContent(User loginUser) {
        String resumeContent = null;
        try {
            resumeContent = redisTemplate.opsForValue().get(loginUser.getResumeId());
        } catch (Exception e) {
            log.warn("Redis 读取简历失败，回退数据库: {}", e.getMessage());
        }
        if (resumeContent == null) {
            Resume resumeFromDB = resumeService.getByResumeId(loginUser.getResumeId());
            if (resumeFromDB == null) throw ResumeException.notFound();
            resumeContent = JSONUtil.toJsonStr(resumeFromDB);
        }
        return resumeContent;
    }

    @Override
    public Flux<String> startInterviewChat(HttpServletRequest request) {
        return startInterviewChat(request, "TECH");
    }

    @Override
    public Flux<String> startInterviewChat(HttpServletRequest request, String interviewType) {
        // 校验全部前置于落库：token 上限/简历存在性先过，失败不留孤儿场次
        User loginUser = userService.getLoginUser(request);
        requireResume(loginUser);
        if (tokenLimitService != null) tokenLimitService.check("interview_stream", loginUser.getId());
        String resumeContent = loadResumeContent(loginUser);
        String type = normalizeType(interviewType);
        // 关闭旧的进行中场次，避免多场 INTERVIEWING 并存、恢复/续聊串场
        lambdaUpdate().eq(InterviewChat::getUserId, loginUser.getId())
                .eq(InterviewChat::getStatus, InterviewChatEnum.INTERVIEWING.name())
                .set(InterviewChat::getStatus, "FINISHED")
                .set(InterviewChat::getUpdatedTime, LocalDateTime.now()).update();
        InterviewChat interviewChat = new InterviewChat();
        interviewChat.setUserId(loginUser.getId());
        interviewChat.setResumeId(loginUser.getResumeId());
        interviewChat.setStatus(InterviewChatEnum.INTERVIEWING.name());
        interviewChat.setInterviewType(type);
        interviewChat.setTitle(typeLabel(type) + " · " + LocalDateTime.now().toString().substring(0, 16).replace('T', ' '));
        interviewChat.setMessageCount(0);
        interviewChat.setCreatedTime(LocalDateTime.now());
        interviewChat.setUpdatedTime(LocalDateTime.now());
        save(interviewChat);
        final Long chatId = interviewChat.getChatId();
        log.info("========== 开始面试流程 chatId={} ==========", chatId);
        String userInput = configuredPersona(type) + extraPrompt() + ("RELAY".equals(type) ? " 现在第1轮：" + configuredPersona("TECH") + " 请以技术面试官身份开场。" : "") + " 面试官你好，这是我的简历内容：" + resumeContent;
        return persistAi(chatId, interViewAssistant.chatStreamWithRag(
            String.valueOf(chatId), userInput, resumeContent, loginUser.getId()));
    }

    @Override
    public Flux<String> continueInterviewChat(HttpServletRequest request, String userInput) {
        com.muyulu.aijavainterviewer.service.TokenLimitService.checkLength("回答", userInput, 5000);
        if (userInput == null || userInput.isBlank())
            throw new ResumeException(30007, "回答不能为空");
        // 校验全部前置于落库：token 上限/简历/进行中场次先过，失败不落孤儿消息
        User loginUser = userService.getLoginUser(request);
        requireResume(loginUser);
        if (tokenLimitService != null) tokenLimitService.check("interview_stream", loginUser.getId());
        InterviewChat chat = currentChat(loginUser.getId());
        if (chat == null) throw new ResumeException(30003, "没有进行中的面试，请先开始面试");
        String resumeContent = loadResumeContent(loginUser);
        log.info("用户 {} 继续面试 chatId={}", loginUser.getId(), chat.getChatId());
        Long chatId = chat.getChatId();
        boolean hasPriorAi = false, interrupted = false;
        java.util.List<InterviewMessage> prior = java.util.List.of();
        {
            prior = interviewMessageMapper.selectList(new LambdaQueryWrapper<InterviewMessage>()
                    .eq(InterviewMessage::getChatId, chatId).eq(InterviewMessage::getRole, "ai")
                    .orderByDesc(InterviewMessage::getId).last("limit 1"));
            hasPriorAi = !prior.isEmpty();
            interrupted = hasPriorAi && prior.get(0).getContent() != null
                    && prior.get(0).getContent().contains("因切页/刷新中断");
        }
        String antiRepeat = antiRepeatInstruction(hasPriorAi, interrupted);
        if (hasPriorAi) {
            String lastQ = prior.get(0).getContent();
            if (lastQ != null && lastQ.length() > 800) lastQ = lastQ.substring(0, 800);
            antiRepeat += "面试官上一问（来自记录）：" + lastQ + " 候选人回答见下。 ";
        }
        saveMessage(chatId, "user", userInput);
        String typedInput;
        if ("RELAY".equals(chat.getInterviewType())) {
            long answered = interviewMessageMapper.selectCount(new LambdaQueryWrapper<InterviewMessage>()
                    .eq(InterviewMessage::getChatId, chatId).eq(InterviewMessage::getRole, "user"));
            String round = relayRound((int) answered);
            boolean switched = answered == 3 || answered == 6;
            typedInput = antiRepeat + persona("RELAY") + " 当前第" + (answered / 3 + 1) + "轮：" + configuredPersona(round)
                    + (switched ? " 本轮刚切换面试官，请先用一句话自我介绍，紧接着在同一条消息里提出你的第一个问题（HR面先请候选人自我介绍），不要只说交接语就停下等回复，不要重复已问问题。" : "")
                    + " " + userInput;
        } else {
            typedInput = antiRepeat + configuredPersona(chat.getInterviewType()) + " " + userInput;
        }
        return persistAi(chatId, interViewAssistant.chatStreamWithRag(
            String.valueOf(chatId), typedInput, resumeContent, loginUser.getId()));
    }
    
    @Override
    public Map<String, Object> finishInterview(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        InterviewChat chat = currentChat(loginUser.getId());
        if (chat == null) {
            InterviewChat last = lambdaQuery().eq(InterviewChat::getUserId, loginUser.getId())
                    .orderByDesc(InterviewChat::getChatId).last("limit 1").one();
            if (last != null && interviewReportMapper.selectCount(new LambdaQueryWrapper<InterviewReport>()
                    .eq(InterviewReport::getChatId, last.getChatId())) > 0) {
                return historyDetail(request, last.getChatId());
            }
            throw new ResumeException(30003, "没有进行中的面试");
        }
        if (interviewReportMapper.selectCount(new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getChatId, chat.getChatId())) > 0) {
            return historyDetail(request, chat.getChatId());
        }
        List<InterviewMessage> msgs = interviewMessageMapper.selectList(
                new LambdaQueryWrapper<InterviewMessage>().eq(InterviewMessage::getChatId, chat.getChatId()).orderByAsc(InterviewMessage::getId));
        long answerCount = msgs.stream().filter(m -> "user".equals(m.getRole())).count();
        PromptConfigService.ScoringRule scoring = promptConfigService.scoringRule();
        if (answerCount == 0 && scoring.noAnswerNoReport()) {
            throw new ResumeException(30006, "还没有作答，不能生成报告，请先回答至少一道题");
        }
        StringBuilder transcript = new StringBuilder();
        for (InterviewMessage m : msgs) transcript.append("ai".equals(m.getRole()) ? "面试官：" : "候选人：").append(m.getContent()).append("\n");
        Integer resumeScore = null;
        Resume resume = resumeService.lambdaQuery().eq(Resume::getResumeId, loginUser.getResumeId()).one();
        if (resume != null && resume.getAnalysisJson() != null) {
            try { resumeScore = JSONUtil.parseObj(resume.getAnalysisJson()).getJSONObject("scores").getInt("overall"); } catch (Exception ignored) {}
        }
        InterviewReport report = new InterviewReport();
        report.setChatId(chat.getChatId()); report.setUserId(loginUser.getId());
        report.setResumeScore(resumeScore); report.setCreatedTime(LocalDateTime.now());
        try {
            String out = interViewAssistant.chat("report-" + chat.getChatId(),
                "根据以下" + typeLabel(chat.getInterviewType()) + "对话生成面试报告，只输出JSON：{\"overallScore\":0-100整数,\"summary\":\"总结\",\"strengths\":\"优点\",\"weaknesses\":\"不足\",\"suggestions\":\"改进建议\"}。对话：\n" + transcript,
                "interview_report", loginUser.getId());
            int a = out.indexOf('{'), b = out.lastIndexOf('}');
            cn.hutool.json.JSONObject j = JSONUtil.parseObj(out.substring(a, b + 1));
            report.setOverallScore(scoring.apply(j.getInt("overallScore", 60), answerCount));
            report.setSummary(j.getStr("summary")); report.setStrengths(j.getStr("strengths"));
            report.setWeaknesses(j.getStr("weaknesses")); report.setSuggestions(j.getStr("suggestions"));
        } catch (com.muyulu.aijavainterviewer.common.exception.BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("报告生成失败，规则兜底", e);
            long answers = answerCount;
            report.setOverallScore(scoring.apply((int) Math.min(85, 50 + answers * 5), answers));
            report.setSummary("共完成 " + answers + " 轮回答（AI报告生成失败，此为规则兜底评分）。");
            report.setStrengths("完成本场面试对话"); report.setWeaknesses("待复盘"); report.setSuggestions("结合对话逐题复盘");
        }
        interviewReportMapper.insert(report);
        chat.setStatus("FINISHED"); chat.setUpdatedTime(LocalDateTime.now()); updateById(chat);
        return historyDetail(request, chat.getChatId());
    }

    @Override
    public List<Map<String, Object>> history(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return lambdaQuery().eq(InterviewChat::getUserId, loginUser.getId())
                .orderByDesc(InterviewChat::getChatId).last("limit 50").list().stream().map(c -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("chatId", c.getChatId()); m.put("title", c.getTitle());
                    m.put("interviewType", c.getInterviewType()); m.put("status", c.getStatus());
                    m.put("messageCount", c.getMessageCount()); m.put("createdTime", c.getCreatedTime());
                    InterviewReport r = interviewReportMapper.selectOne(new LambdaQueryWrapper<InterviewReport>().eq(InterviewReport::getChatId, c.getChatId()));
                    if (r != null) { m.put("overallScore", r.getOverallScore()); m.put("resumeScore", r.getResumeScore()); }
                    return m;
                }).toList();
    }

    @Override
    public Map<String, Object> historyDetail(HttpServletRequest request, Long chatId) {
        User loginUser = userService.getLoginUser(request);
        InterviewChat chat = lambdaQuery().eq(InterviewChat::getChatId, chatId)
                .eq(InterviewChat::getUserId, loginUser.getId()).one();
        if (chat == null) throw new ResumeException(30004, "面试记录不存在");
        Map<String, Object> m = new HashMap<>();
        m.put("chatId", chat.getChatId()); m.put("title", chat.getTitle());
        m.put("interviewType", chat.getInterviewType()); m.put("status", chat.getStatus());
        m.put("createdTime", chat.getCreatedTime());
        m.put("messages", interviewMessageMapper.selectList(new LambdaQueryWrapper<InterviewMessage>()
                .eq(InterviewMessage::getChatId, chatId).orderByAsc(InterviewMessage::getId)));
        m.put("report", interviewReportMapper.selectOne(new LambdaQueryWrapper<InterviewReport>().eq(InterviewReport::getChatId, chatId)));
        return m;
    }

    @Override
    public QuestionPoolVO generateQuestionPool(HttpServletRequest request,
                                              MultipartFile resumeFile,
                                              Integer questionCount) {
        User loginUser = userService.getLoginUser(request);
        log.info("========== 用户 {} 开始生成问题池 ==========", loginUser.getId());
        
        // 构建 Graph State
        InterviewGraphState state = new InterviewGraphState();
        state.setResumeFile(resumeFile);
        state.setQuestionCount(com.muyulu.aijavainterviewer.service.TokenLimitService.clampQuestionCount(questionCount, 20));
        state.setUserId(loginUser.getId());
        state.setResumeId(loginUser.getResumeId());
        
        // 调用 Graph 服务生成问题池
        QuestionPool questionPool = interviewGraphService.generateQuestionPool(state);
        
        log.info("========== 问题池生成完成, 共 {} 道题 ==========", questionPool.getTotalCount());
        
        // 转换为 VO
        QuestionPoolVO questionPoolVO = convertToVO(questionPool);
        redisTemplate.opsForValue()
                .set(RedisKeyConstant.QUESTION_POOL_PREFIX + loginUser.getId() + ":" + loginUser.getResumeId(),
                        JSONUtil.toJsonStr(questionPoolVO), 1, TimeUnit.HOURS);
        log.info("问题池已缓存至 Redis，Key: {}", RedisKeyConstant.QUESTION_POOL_PREFIX + loginUser.getId() + ":" + loginUser.getResumeId());
        return questionPoolVO;
    }

    @Override
    public QuestionPoolVO generateQuestionPoolFromCurrent(HttpServletRequest request, Integer questionCount) {
        User loginUser = userService.getLoginUser(request);
        requireResume(loginUser);
        Resume resume = resumeService.lambdaQuery().eq(Resume::getResumeId, loginUser.getResumeId()).one();
        if (resume == null) {
            throw ResumeException.notFound();
        }
        String content = "专业知识：" + nullToEmpty(resume.getProfessionalKnowledge())
                + "\n项目经验：" + nullToEmpty(resume.getProjectExperience())
                + "\n实习经验：" + nullToEmpty(resume.getInternshipExperience());
        InterviewGraphState state = new InterviewGraphState();
        state.setResumeContent(content);
        state.setQuestionCount(com.muyulu.aijavainterviewer.service.TokenLimitService.clampQuestionCount(questionCount, 20));
        state.setUserId(loginUser.getId());
        state.setResumeId(loginUser.getResumeId());
        QuestionPool questionPool = interviewGraphService.generateQuestionPool(state);
        QuestionPoolVO vo = convertToVO(questionPool);
        redisTemplate.opsForValue().set(
                RedisKeyConstant.QUESTION_POOL_PREFIX + loginUser.getId() + ":" + loginUser.getResumeId(),
                JSONUtil.toJsonStr(vo), 1, TimeUnit.HOURS);
        return vo;
    }

    private String nullToEmpty(String s) { return s == null ? "" : s; }

    @Override
    public QuestionPoolVO preloadQuestionPool(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        String key = RedisKeyConstant.QUESTION_POOL_PREFIX + loginUser.getId() + ":" + loginUser.getResumeId();
        String poolJson = redisTemplate.opsForValue().get(key);
        if (poolJson != null) {
            log.info("预加载问题池成功，Redis Key: {}, 内容: {}", key, poolJson);
            return JSONUtil.toBean(poolJson, QuestionPoolVO.class);
        }
        log.info("预加载问题池失败");
        return null;
    }

    /**
     * 将 QuestionPool 转换为前端展示的 VO
     */
    private QuestionPoolVO convertToVO(QuestionPool pool) {
        // 转换问题列表
        List<QuestionVO> questionVOs = pool.getAllQuestions().stream()
                .map(q -> QuestionVO.builder()
                        .content(q.getContent())
                        .category(q.getCategory())
                        .level(q.getLevel() != null ? q.getLevel().getDescription() : "未知")
                        .keywords(q.getKeywords())
                        .build())
                .toList();
        
        // 统计分类数量
        Map<String, Integer> categoryStats = pool.getByCategory().entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().size()
                ));
        
        // 统计难度数量
        Map<String, Integer> levelStats = pool.getByLevel().entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        e -> e.getKey().getDescription(),
                        e -> e.getValue().size()
                ));
        
        return QuestionPoolVO.builder()
                .poolId(pool.getPoolId())
                .totalCount(pool.getTotalCount())
                .questions(questionVOs)
                .categoryStats(categoryStats)
                .levelStats(levelStats)
                .suggestions(pool.getInterviewSuggestions())
                .generatedAt(pool.getGeneratedAt())
                .build();
    }

    private void requireResume(User loginUser) {
        if (loginUser.getResumeId() == null || loginUser.getResumeId().isBlank()) {
            throw new ResumeException(30001, "请先上传简历再开始面试");
        }
    }
}

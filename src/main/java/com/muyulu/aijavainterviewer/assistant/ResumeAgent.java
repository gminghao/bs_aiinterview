package com.muyulu.aijavainterviewer.assistant;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.muyulu.aijavainterviewer.model.vo.ResumeVo;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import com.muyulu.aijavainterviewer.service.AiCallLogService;
import com.muyulu.aijavainterviewer.service.PromptConfigService;
import com.muyulu.aijavainterviewer.service.TokenLimitService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

@Component
public class ResumeAgent {

    private final ChatModel chatModel;

    @Resource
    private PromptConfigService promptConfigService;
    @Resource
    private AiCallLogService aiCallLogService;
    @Resource
    private TokenLimitService tokenLimitService;
    private String analysisSchema = """
        {
          "$schema": "https://json-schema.org/draft/2020-12/schema",
          "type": "object",
          "properties": {
            "professionalKnowledge": {
              "type": "string",
              "description": "专业知识"
            },
            "projectExperience": {
              "type": "string",
              "description": "项目经验"
            },
            "internshipExperience": {
              "type": "string",
              "description": "实习经验"
            },
            "analysis": {
              "type": "object",
              "description": "简历动态分析",
              "properties": {
                "aiQualityScore": {"type": "integer", "description": "表达质量分0-100"},
                "highlights": {"type": "array", "items": {"type": "object", "properties": {
                  "title": {"type": "string"}, "description": {"type": "string"}, "evidence": {"type": "string"}}}},
                "suggestions": {"type": "array", "items": {"type": "object", "properties": {
                  "title": {"type": "string"}, "description": {"type": "string"}, "evidence": {"type": "string"}, "action": {"type": "string"}}}},
                "keywords": {"type": "array", "items": {"type": "string"}, "description": "技能关键词"}
              }
            },
            "createTime": {
              "type": "string",
              "format": "date-time",
              "description": "创建时间"
            },
            "updateTime": {
              "type": "string",
              "format": "date-time",
              "description": "更新时间"
            }
          },
          "additionalProperties": false
}""";


    public ResumeAgent(@Qualifier("dashScopeChatModel") ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    private ReactAgent buildAgent() {
        String systemPrompt = promptConfigService != null
                ? promptConfigService.get(PromptConfigService.KEY_RESUME)
                : PromptConfigService.DEFAULTS.get(PromptConfigService.KEY_RESUME);
        return ReactAgent.builder()
                .name("ResumeAgent")
                .model(chatModel)
                .systemPrompt(systemPrompt
                        + "你输出的JSON结构必须是纯净JSON内容，以'{'开头，以'}'结尾，不能包含任何多余的文本描述。")
                .outputSchema(analysisSchema)
                .build();
    }

    public String analyzeResume(String resumeContent) throws GraphRunnerException {
        return analyzeResume(resumeContent, null);
    }

    public String analyzeResume(String resumeContent, Long userId) throws GraphRunnerException {
        if (tokenLimitService != null) tokenLimitService.check("resume_analysis", userId);
        String input = resumeContent == null ? "" : resumeContent;
        if (input.length() > 30000) input = input.substring(0, 30000);
        long start = System.currentTimeMillis();
        try {
            AssistantMessage call = buildAgent().call(input);
            Integer total = null;
            try {
                Object u = call.getMetadata() == null ? null : call.getMetadata().get("usage");
                if (u instanceof org.springframework.ai.chat.metadata.Usage usage) total = usage.getTotalTokens();
                else if (u instanceof Number n) total = n.intValue();
            } catch (Exception ignored) {}
            if (aiCallLogService != null) aiCallLogService.record(
                    "resume_analysis", userId, System.currentTimeMillis() - start, true, null, null, null, total);
            return call.getText();
        } catch (GraphRunnerException | RuntimeException e) {
            if (aiCallLogService != null) aiCallLogService.record(
                    "resume_analysis", userId, System.currentTimeMillis() - start, false, e.getMessage());
            throw e;
        }
    }
}

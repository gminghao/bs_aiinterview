package com.muyulu.aijavainterviewer.service;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * AI 调用埋点：记录场景/用户/耗时/成功失败/token（模型返回 usage 才记）。
 * 写入失败只打日志，绝不影响主流程。数据自上线起积累，历史无法补。
 */
@Slf4j
@Service
public class AiCallLogService {

    @Resource
    private JdbcTemplate jdbcTemplate;

    public void record(String scene, Long userId, long durationMs, boolean success, String error,
                       Integer promptTokens, Integer completionTokens, Integer totalTokens) {
        try {
            jdbcTemplate.update(
                    "insert into ai_call_log(scene, user_id, duration_ms, success, error_message, prompt_tokens, completion_tokens, total_tokens) values (?,?,?,?,?,?,?,?)",
                    scene, userId, durationMs, success,
                    error == null ? null : (error.length() > 500 ? error.substring(0, 500) : error),
                    promptTokens, completionTokens, totalTokens);
        } catch (Exception e) {
            log.warn("AI调用埋点写入失败 scene={}: {}", scene, e.getMessage());
        }
    }

    public void record(String scene, Long userId, long durationMs, boolean success, String error) {
        record(scene, userId, durationMs, success, error, null, null, null);
    }

    /** 流式取消记账：success=false；已收到带 usage 的响应时一并记 token，避免取消逃逸额度统计。 */
    public void recordCancelled(String scene, Long userId, long durationMs, ChatResponse response) {
        Integer prompt = null, completion = null, total = null;
        try {
            if (response != null && response.getMetadata() != null
                    && response.getMetadata().getUsage() != null) {
                Usage usage = response.getMetadata().getUsage();
                prompt = usage.getPromptTokens();
                completion = usage.getCompletionTokens();
                total = usage.getTotalTokens();
            }
        } catch (Exception ignored) {
        }
        record(scene, userId, durationMs, false, "客户端取消/流中断", prompt, completion, total);
    }

    /** 从 ChatResponse 提取 usage 并记录（无 usage 时 token 留空，不编造）。 */
    public void recordResponse(String scene, Long userId, long durationMs, ChatResponse response) {
        Integer prompt = null, completion = null, total = null;
        try {
            if (response != null && response.getMetadata() != null) {
                Usage usage = response.getMetadata().getUsage();
                if (usage != null) {
                    prompt = usage.getPromptTokens();
                    completion = usage.getCompletionTokens();
                    total = usage.getTotalTokens();
                }
            }
        } catch (Exception ignored) {
        }
        record(scene, userId, durationMs, true, null, prompt, completion, total);
    }
}

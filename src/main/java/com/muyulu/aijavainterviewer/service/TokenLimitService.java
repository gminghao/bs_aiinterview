package com.muyulu.aijavainterviewer.service;

import cn.hutool.json.JSONUtil;
import com.muyulu.aijavainterviewer.common.exception.BusinessException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Set;

/** 全站每日 token 软上限：调用前查今日已记账总量，达到上限拦截（并发下可略超，非硬预扣）。 */
@Slf4j
@Service
public class TokenLimitService {
    private static final Set<String> EXEMPT = Set.of("health_check", "prompt_test");
    @Resource private PromptConfigService promptConfigService;
    @Resource private JdbcTemplate jdbcTemplate;

    /**
     * 严格读取日上限：null=读取失败（与「未配置/0=不限」区分）。
     * PromptConfigService.get 失败时回退默认值，无法区分，故这里直查 prompt_config。
     */
    Long dailyLimitOrNull() {
        try {
            java.util.List<String> rows = jdbcTemplate.queryForList(
                    "select content from prompt_config where config_key=?", String.class,
                    PromptConfigService.KEY_TOKEN_LIMIT);
            if (rows.isEmpty() || rows.get(0) == null || rows.get(0).isBlank()) return 0L; // 未配置=不限
            String raw = rows.get(0).trim();
            long v = raw.startsWith("{") ? JSONUtil.parseObj(raw).getLong("dailyLimit", 0L) : Long.parseLong(raw);
            return Math.max(0, v);
        } catch (Exception e) {
            log.warn("读取 token 日上限失败: {}", e.getMessage());
            return null;
        }
    }

    /** 管理端展示用：读取失败按 0 显示（拦截逻辑走 dailyLimitOrNull 严格区分）。 */
    public long dailyLimit() {
        Long v = dailyLimitOrNull();
        return v == null ? 0 : v;
    }

    /** 今日用量：null=查询失败（与真实 0 区分）。 */
    Long todayTokensOrNull() {
        try {
            Long v = jdbcTemplate.queryForObject(
                "select coalesce(sum(total_tokens),0) from ai_call_log where created_time >= current_date", Long.class);
            return v == null ? 0L : v;
        } catch (Exception e) {
            log.warn("查询今日 token 用量失败: {}", e.getMessage());
            return null;
        }
    }

    public long todayTokens() {
        Long v = todayTokensOrNull();
        return v == null ? 0 : v;
    }

    /** userId 预留分级上限扩展位；当前全站统一。配置/用量读取失败 fail-closed，不按不限放行。 */
    public void check(String scene, Long userId) {
        if (scene != null && EXEMPT.contains(scene)) return;
        Long limit = dailyLimitOrNull();
        if (limit == null) throw new BusinessException(503, "AI 额度配置读取失败，请稍后重试");
        if (limit <= 0) return;
        Long used = todayTokensOrNull();
        if (used == null) throw new BusinessException(503, "AI 用量查询失败，请稍后重试");
        if (used >= limit) throw new BusinessException(429, "今日 AI 额度已用完，明天恢复");
    }

    public static void checkLength(String name, String s, int max) {
        if (s != null && s.length() > max) throw new BusinessException(400, name + "过长，最多 " + max + " 字");
    }
    public static int clampQuestionCount(Integer n, int def) {
        if (n == null || n <= 0) return def;
        return Math.min(n, 30);
    }
}

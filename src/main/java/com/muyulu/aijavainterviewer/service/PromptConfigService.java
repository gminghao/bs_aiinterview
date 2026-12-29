package com.muyulu.aijavainterviewer.service;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统提示词配置：技术/HR/压力/简历分析四类 + 评分规则。
 * prompt_config 存当前值，prompt_config_version 存每次保存的历史版本（可回滚）。
 * DB 无记录或读取失败时回退到代码默认，保证面试不因配置缺失中断。
 */
@Slf4j
@Service
public class PromptConfigService {

    public static final String KEY_TECH = "prompt_tech";
    public static final String KEY_HR = "prompt_hr";
    public static final String KEY_PRESSURE = "prompt_pressure";
    public static final String KEY_RESUME = "prompt_resume_analysis";
    public static final String KEY_SCORING = "scoring_rule";
    public static final String KEY_EXTRA = "interviewer_extra";
    public static final String KEY_TOKEN_LIMIT = "token_limit_daily";

    public static final List<String> KEYS = List.of(KEY_TECH, KEY_HR, KEY_PRESSURE, KEY_RESUME, KEY_SCORING);

    public static final Map<String, String> DEFAULTS = new LinkedHashMap<>();
    static {
        DEFAULTS.put(KEY_TECH, "本场是技术面：侧重技术原理、项目细节与工程实践。根据候选人简历提问，追问项目细节与原理，回答含糊时继续深挖。");
        DEFAULTS.put(KEY_HR, "本场是HR面：侧重职业规划、沟通表达、稳定性、团队协作与求职动机，少问底层技术细节。");
        DEFAULTS.put(KEY_PRESSURE, "本场是压力面：追问尖锐、节奏快、对含糊回答连续深挖，但保持专业、不人身攻击。");
        DEFAULTS.put(KEY_RESUME, "你是专业的简历分析专家，擅长提取和结构化简历信息，并给出有证据的优化建议。"
                + "analysis.highlights 与 suggestions 各最多3条，每条必须引用简历原文作为 evidence，没有原文证据的不要输出，禁止编造用户没有的经历。"
                + "aiQualityScore 是表达质量分(0-100)，按表达清晰度、职责具体度、成果量化程度评估。");
        DEFAULTS.put(KEY_TOKEN_LIMIT, "{\"dailyLimit\":0}");
        DEFAULTS.put(KEY_SCORING, "{\"completionWeight\":40,\"singleAnswerCap\":30,\"noAnswerNoReport\":true,\"expectedAnswers\":9}");
    }

    @Resource
    private JdbcTemplate jdbcTemplate;

    /** 当前值：DB 有非空记录用 DB，否则用默认。 */
    public String get(String key) {
        try {
            List<String> rows = jdbcTemplate.queryForList(
                    "select content from prompt_config where config_key=?", String.class, key);
            if (!rows.isEmpty() && rows.get(0) != null && !rows.get(0).isBlank()) return rows.get(0);
        } catch (Exception e) {
            log.warn("读取提示词配置失败 key={}: {}", key, e.getMessage());
        }
        return DEFAULTS.getOrDefault(key, "");
    }

    public Map<String, Object> detail(String key) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("content", get(key));
        m.put("defaultContent", DEFAULTS.getOrDefault(key, ""));
        m.put("version", 1);
        m.put("updatedBy", null);
        m.put("updatedTime", null);
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "select version, updated_by as \"updatedBy\", updated_time as \"updatedTime\" from prompt_config where config_key=?", key);
            if (!rows.isEmpty()) {
                m.put("version", rows.get(0).get("version") == null ? 1 : rows.get(0).get("version"));
                m.put("updatedBy", rows.get(0).get("updatedBy"));
                m.put("updatedTime", rows.get(0).get("updatedTime"));
            }
        } catch (Exception e) {
            log.warn("读取提示词元信息失败 key={}: {}", key, e.getMessage());
        }
        return m;
    }

    public List<Map<String, Object>> allDetails() {
        return KEYS.stream().map(this::detail).toList();
    }

    /** 保存新版本：写当前值 + 追加历史版本，返回新版本号。 */
    public int save(String key, String content, String updatedBy) {
        if (!KEYS.contains(key) && !KEY_EXTRA.equals(key) && !KEY_TOKEN_LIMIT.equals(key)) throw new IllegalArgumentException("未知配置项: " + key);
        Integer cur = null;
        List<Integer> rows = jdbcTemplate.queryForList(
                "select version from prompt_config where config_key=?", Integer.class, key);
        if (!rows.isEmpty()) cur = rows.get(0);
        int next = (cur == null ? 1 : cur) + 1;
        if (rows.isEmpty()) {
            jdbcTemplate.update("insert into prompt_config(config_key, content, updated_by, version, updated_time) values (?,?,?,?,now())",
                    key, content, updatedBy, next);
        } else {
            jdbcTemplate.update("update prompt_config set content=?, updated_by=?, version=?, updated_time=now() where config_key=?",
                    content, updatedBy, next, key);
        }
        jdbcTemplate.update("insert into prompt_config_version(config_key, version, content, updated_by) values (?,?,?,?)",
                key, next, content, updatedBy);
        return next;
    }

    public List<Map<String, Object>> versions(String key) {
        return jdbcTemplate.queryForList(
                "select id, version, content, updated_by as \"updatedBy\", created_time as \"createdTime\" "
                        + "from prompt_config_version where config_key=? order by version desc limit 30", key);
    }

    /** 回滚到某个历史版本（本质是把该版本内容存为新版本，历史不丢）。 */
    public int rollback(String key, long versionId, String updatedBy) {
        List<String> rows = jdbcTemplate.queryForList(
                "select content from prompt_config_version where id=? and config_key=?", String.class, versionId, key);
        if (rows.isEmpty()) throw new IllegalArgumentException("历史版本不存在");
        return save(key, rows.get(0), updatedBy);
    }

    public int resetDefault(String key, String updatedBy) {
        return save(key, DEFAULTS.getOrDefault(key, ""), updatedBy);
    }

    // ---------- 评分规则 ----------
    public record ScoringRule(int completionWeight, int singleAnswerCap, boolean noAnswerNoReport, int expectedAnswers) {
        public static ScoringRule defaults() { return new ScoringRule(40, 30, true, 9); }

        public static ScoringRule parse(String json) {
            try {
                JSONObject j = JSONUtil.parseObj(json);
                return new ScoringRule(
                        clamp(j.getInt("completionWeight", 40), 0, 100),
                        clamp(j.getInt("singleAnswerCap", 30), 0, 100),
                        j.getBool("noAnswerNoReport", true),
                        Math.max(1, j.getInt("expectedAnswers", 9)));
            } catch (Exception e) {
                return defaults();
            }
        }

        private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

        /**
         * 最终分 = AI 质量分与完成度分按权重合成；只答 1 题时不超过封顶分。
         * 例：权重40、封顶30、期望9题，AI给90、只答1题 → min(54+4, 30)=30，不再出现少答60分。
         */
        public int apply(int aiScore, long answers) {
            int ai = clamp(aiScore, 0, 100);
            double completion = Math.min(1.0, (double) answers / expectedAnswers) * 100;
            double w = completionWeight / 100.0;
            int score = (int) Math.round(ai * (1 - w) + completion * w);
            if (answers <= 1) score = Math.min(score, singleAnswerCap);
            return clamp(score, 0, 100);
        }
    }

    public ScoringRule scoringRule() {
        return ScoringRule.parse(get(KEY_SCORING));
    }
}

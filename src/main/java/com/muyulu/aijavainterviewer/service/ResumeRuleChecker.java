package com.muyulu.aijavainterviewer.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 简历常规检查（规则引擎）：结果透明可解释，答辩可讲清评分来源。
 * 实习/GitHub 只展示不进分母，避免对应届生不公平扣分。
 */
@Component
public class ResumeRuleChecker {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern PHONE = Pattern.compile("1[3-9]\\d{9}");
    private static final Pattern LINK = Pattern.compile("(github\\.com|gitee\\.com|https?://[\\w.-]+\\.(io|com|cn|dev|me))", Pattern.CASE_INSENSITIVE);
    private static final Pattern QUANT = Pattern.compile("(降低|提升|提高|减少|优化|增长|达到|超过)[^，。；\\n]{0,12}\\d+(\\.\\d+)?\\s*(%|ms|s|秒|倍|万|千|个|条|次|人|QPS|TPS)?|\\d+(\\.\\d+)?\\s*(%|ms|QPS|TPS)");
    private static final Pattern EDUCATION = Pattern.compile("(大学|学院|本科|硕士|专科|学历|教育背景|专业)");
    private static final Pattern SKILL = Pattern.compile("(Java|Spring|MySQL|Redis|Vue|Python|Docker|Linux|Git|SQL|JavaScript|TypeScript)", Pattern.CASE_INSENSITIVE);

    public record Check(String code, String label, String status, String evidence) {}

    public record Result(List<Check> checks, int ruleScore) {}

    public Result check(String resumeText, String professionalKnowledge,
                        String projectExperience, String internshipExperience) {
        String text = resumeText == null ? "" : resumeText;
        List<Check> checks = new ArrayList<>();
        int earned = 0;
        int total = 0;

        total += 10; earned += add(checks, "EMAIL", "邮箱", EMAIL.matcher(text).find(), 10,
                "检测到邮箱地址", "未检测到邮箱，建议补充");
        total += 10; earned += add(checks, "PHONE", "手机号", PHONE.matcher(text).find(), 10,
                "检测到手机号", "未检测到手机号，建议补充");
        total += 10; earned += add(checks, "EDUCATION", "教育经历", EDUCATION.matcher(text).find(), 10,
                "包含教育背景信息", "未检测到教育经历");
        boolean hasSkill = SKILL.matcher(text).find()
                || (professionalKnowledge != null && !professionalKnowledge.isBlank());
        total += 15; earned += add(checks, "SKILL", "专业技能", hasSkill, 15,
                "检测到技术栈关键词", "未检测到明确技能关键词");
        boolean hasProject = projectExperience != null && !projectExperience.isBlank();
        total += 20; earned += add(checks, "PROJECT", "项目经历", hasProject, 20,
                "包含项目经历", "未检测到项目经历，面试缺少可追问内容");
        boolean hasQuant = QUANT.matcher(text).find()
                || (projectExperience != null && QUANT.matcher(projectExperience).find());
        total += 10; earned += add(checks, "QUANT", "量化成果", hasQuant, 10,
                "项目包含量化数据", "项目缺量化成果，建议补响应时间/数据量/接口数等数字");
        total += 5; earned += add(checks, "LENGTH", "内容完整度", text.length() >= 200, 5,
                "简历内容较完整", "简历文本偏短，信息可能不完整");

        // 只展示、不进分母
        boolean hasLink = LINK.matcher(text).find();
        checks.add(new Check("LINK", "GitHub / 博客链接", hasLink ? "GREEN" : "YELLOW",
                hasLink ? "检测到作品链接" : "未检测到 GitHub 或博客链接，建议补充"));
        boolean hasInternship = internshipExperience != null && !internshipExperience.isBlank();
        checks.add(new Check("INTERNSHIP", "实习经历", hasInternship ? "GREEN" : "YELLOW",
                hasInternship ? "包含实习经历" : "未检测到实习经历，可把项目经历写厚弥补"));

        int score = total == 0 ? 0 : Math.round(earned * 100f / total);
        return new Result(checks, score);
    }

    private int add(List<Check> checks, String code, String label, boolean pass,
                    int weight, String okEvidence, String failEvidence) {
        checks.add(new Check(code, label, pass ? "GREEN" : "RED", pass ? okEvidence : failEvidence));
        return pass ? weight : 0;
    }

    /** 综合分：规则 70% + AI 表达 30%；AI 缺失时只用规则分。 */
    public static int overallScore(int ruleScore, Integer aiScore) {
        if (aiScore == null) return ruleScore;
        int clamped = Math.max(0, Math.min(100, aiScore));
        return Math.round(ruleScore * 0.7f + clamped * 0.3f);
    }

    public static Map<String, Object> toAnalysisMap(Result result, Map<String, Object> aiAnalysis) {
        Map<String, Object> analysis = new LinkedHashMap<>();
        if (aiAnalysis != null) analysis.putAll(aiAnalysis);
        // Check 是 record，Hutool JSON 序列化不出 record 组件（会变成 {}），必须先转 Map
        analysis.put("checks", result.checks().stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", c.code());
            m.put("label", c.label());
            m.put("status", c.status());
            m.put("evidence", c.evidence());
            return m;
        }).toList());
        Integer aiScore = null;
        Object raw = analysis.get("aiQualityScore");
        if (raw instanceof Number n) aiScore = n.intValue();
        Map<String, Object> scores = new LinkedHashMap<>();
        scores.put("ruleScore", result.ruleScore());
        scores.put("aiScore", aiScore);
        scores.put("overall", overallScore(result.ruleScore(), aiScore));
        analysis.put("scores", scores);
        return analysis;
    }
}

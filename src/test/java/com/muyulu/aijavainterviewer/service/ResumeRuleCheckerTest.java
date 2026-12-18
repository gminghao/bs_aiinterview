package com.muyulu.aijavainterviewer.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResumeRuleCheckerTest {

    private final ResumeRuleChecker checker = new ResumeRuleChecker();

    private static final String FULL = """
            张三 Java后端开发
            13800138000 zhangsan@example.com github.com/zhangsan
            XX大学 软件工程 本科
            技能 Java Spring Boot MySQL Redis Docker
            项目 电商系统 使用Spring Boot开发订单模块与用户认证 负责接口设计与数据库优化 引入Redis缓存热点数据 接口响应时间降低30% 系统支持高并发访问 完成单元测试与部署上线全流程
            """;

    @Test
    void fullResumeScoresHigh() {
        var r = checker.check(FULL, "Java Spring", "电商系统 响应时间降低30%", "");
        assertTrue(r.ruleScore() >= 90, "score=" + r.ruleScore());
        assertTrue(r.checks().stream().allMatch(c -> !"RED".equals(c.status())));
    }

    @Test
    void missingContactDeducts() {
        var r = checker.check("李四 Java Spring 项目经历 电商系统", "Java", "电商", "");
        assertTrue(r.checks().stream().anyMatch(c -> "EMAIL".equals(c.code()) && "RED".equals(c.status())));
        assertTrue(r.ruleScore() < 80);
    }

    @Test
    void noInternshipIsYellowNotRed() {
        var r = checker.check(FULL, "Java", "项目", "");
        var internship = r.checks().stream().filter(c -> "INTERNSHIP".equals(c.code())).findFirst().orElseThrow();
        assertEquals("YELLOW", internship.status());
    }

    @Test
    void quantDetection() {
        var withQuant = checker.check(FULL, "Java", "响应时间降低30%", "");
        assertTrue(withQuant.checks().stream().anyMatch(c -> "QUANT".equals(c.code()) && "GREEN".equals(c.status())));
        var noQuant = checker.check("王五 13900139000 a@b.com 大学 Java 项目做了很多功能", "Java", "做了很多功能", "");
        assertTrue(noQuant.checks().stream().anyMatch(c -> "QUANT".equals(c.code()) && "RED".equals(c.status())));
    }

    @Test
    void overallScoreWeights() {
        assertEquals(79, ResumeRuleChecker.overallScore(78, 82));
        assertEquals(78, ResumeRuleChecker.overallScore(78, null));
        assertEquals(100, ResumeRuleChecker.overallScore(100, 150));
    }

    @Test
    void analysisMapMergesAiAndRules() {
        var r = checker.check(FULL, "Java", "项目 降低30%", "");
        Map<String, Object> analysis = ResumeRuleChecker.toAnalysisMap(r, Map.of("aiQualityScore", 80));
        assertTrue(analysis.containsKey("checks"));
        // checks 必须序列化出字段（record 直接进 JSON 会变成 {}，前端渲染会崩）
        String json = cn.hutool.json.JSONUtil.toJsonStr(analysis);
        assertTrue(json.contains("\"status\":\"GREEN\""), json);
        assertTrue(json.contains("\"code\":\"EMAIL\""), json);
        @SuppressWarnings("unchecked")
        Map<String, Object> scores = (Map<String, Object>) analysis.get("scores");
        assertEquals(80, scores.get("aiScore"));
        assertNotNull(scores.get("overall"));
    }
}

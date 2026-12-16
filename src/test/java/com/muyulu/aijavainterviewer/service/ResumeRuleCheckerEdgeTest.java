package com.muyulu.aijavainterviewer.service;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class ResumeRuleCheckerEdgeTest {
    private final ResumeRuleChecker checker = new ResumeRuleChecker();
    @Test void emptyResumeLowScoreNoCrash() {
        var r = checker.check("", "", "", "");
        assertTrue(r.ruleScore() < 30);
        assertEquals(9, r.checks().size());
    }
    @Test void nullInputsSafe() {
        var r = checker.check(null, null, null, null);
        assertNotNull(r.checks());
    }
    @Test void aiScoreClamped() {
        assertEquals(100, ResumeRuleChecker.overallScore(100, 150));
        assertEquals(70, ResumeRuleChecker.overallScore(100, -50));
    }
    @Test void githubMissingIsYellowNotRed() {
        var r = checker.check("a@b.com 13800000000 本科 Java 项目 降低30% " + "x".repeat(250), "Java", "项目", "");
        var gh = r.checks().stream().filter(c -> "LINK".equals(c.code())).findFirst().orElseThrow();
        assertEquals("YELLOW", gh.status());
    }
}

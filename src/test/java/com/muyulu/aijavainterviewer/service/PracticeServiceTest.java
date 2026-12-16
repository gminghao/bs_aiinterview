package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.assistant.InterViewAssistant;
import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import com.muyulu.aijavainterviewer.mapper.*;
import com.muyulu.aijavainterviewer.model.entity.*;
import com.muyulu.aijavainterviewer.model.vo.PracticeVO;
import com.muyulu.aijavainterviewer.service.impl.PracticeServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PracticeServiceTest {

    @Mock UserService userService;
    @Mock ResumeService resumeService;
    @Mock InterviewGraphService interviewGraphService;
    @Mock InterViewAssistant interViewAssistant;
    @Mock PracticePoolMapper poolMapper;
    @Mock PracticeQuestionMapper questionMapper;
    @Mock PracticeAttemptMapper attemptMapper;
    @Mock MistakeBookMapper mistakeBookMapper;
    @Mock org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Mock org.springframework.transaction.PlatformTransactionManager transactionManager;
    @InjectMocks PracticeServiceImpl service;

    private PracticeQuestion question() {
        PracticeQuestion q = new PracticeQuestion();
        q.setId(10L); q.setUserId(1L); q.setContent("Redis 缓存穿透怎么解决？");
        q.setKeyPoints("[\"布隆过滤器\",\"空值缓存\",\"参数校验\"]");
        q.setSuggestedAnswer("布隆过滤器拦截不存在的 key，空值缓存兜底。");
        return q;
    }

    @Test
    void judgePassAtSixtyPercent() {
        when(questionMapper.selectById(10L)).thenReturn(question());
        when(interViewAssistant.chatOnce(eq("practice_judge"), eq(1L), anyString(), anyString()))
                .thenReturn("{\"hits\":[{\"index\":0,\"evidence\":\"布隆过滤器拦截\"},{\"index\":1,\"evidence\":\"空值缓存\"}],\"analysis\":\"缺参数校验\"}");
        PracticeVO.JudgeResult r = service.submitAttempt(1L, 10L, "用布隆过滤器拦截，再对空结果做空值缓存处理");
        assertTrue(r.getCorrect()); // 2/3 >= 60%
        assertEquals(2, r.getHitCount());
        assertEquals(List.of("参数校验"), r.getMissedPoints());
        verify(attemptMapper).insert(any(PracticeAttempt.class));
    }

    @Test
    void judgeFailBelowSixtyPercent() {
        when(questionMapper.selectById(10L)).thenReturn(question());
        when(interViewAssistant.chatOnce(anyString(), anyLong(), anyString(), anyString()))
                .thenReturn("```json\n{\"hits\":[{\"index\":0,\"evidence\":\"布隆过滤器\"}],\"analysis\":\"只答到一点\"}\n```");
        PracticeVO.JudgeResult r = service.submitAttempt(1L, 10L, "我记得可以用布隆过滤器来处理这个问题吧");
        assertFalse(r.getCorrect()); // 1/3 < 60%
        assertEquals(2, r.getMissedPoints().size());
    }

    @Test
    void hallucinatedEvidenceRejected() {
        when(questionMapper.selectById(10L)).thenReturn(question());
        when(interViewAssistant.chatOnce(anyString(), anyLong(), anyString(), anyString()))
                .thenReturn("{\"hits\":[{\"index\":0,\"evidence\":\"布隆过滤器拦截非法ID\"},{\"index\":1,\"evidence\":\"空值缓存带TTL\"}],\"analysis\":\"x\"}");
        PracticeVO.JudgeResult r = service.submitAttempt(1L, 10L, "先讲结论和原理，再结合项目场景说明取舍和验证方法");
        assertFalse(r.getCorrect());
        assertEquals(0, r.getHitCount());
    }

    @Test
    void shortAnswerSkipsAi() {
        when(questionMapper.selectById(10L)).thenReturn(question());
        PracticeVO.JudgeResult r = service.submitAttempt(1L, 10L, "不知道");
        assertFalse(r.getCorrect());
        assertEquals(0, r.getHitCount());
        assertEquals(3, r.getMissedPoints().size());
        verifyNoInteractions(interViewAssistant);
    }

    @Test
    void judgeParseFailureThrowsNoFakeJudge() {
        when(questionMapper.selectById(10L)).thenReturn(question());
        when(interViewAssistant.chatOnce(anyString(), anyLong(), anyString(), anyString()))
                .thenReturn("这不是 JSON");
        assertThrows(ResumeException.class,
                () -> service.submitAttempt(1L, 10L, "这是一个足够长的回答用来触发判题逻辑测试"));
        verify(attemptMapper, never()).insert(any(PracticeAttempt.class));
    }

    @Test
    void otherUsersQuestionRejected() {
        PracticeQuestion q = question(); q.setUserId(2L);
        when(questionMapper.selectById(10L)).thenReturn(q);
        assertThrows(ResumeException.class, () -> service.submitAttempt(1L, 10L, "足够长的回答内容用来测试归属校验"));
    }

    @Test
    void toMistakeBookIdempotent() {
        PracticeAttempt a = new PracticeAttempt();
        a.setId(5L); a.setUserId(1L); a.setQuestionId(10L);
        a.setUserAnswer("我的回答"); a.setMissedPoints("[\"参数校验\"]"); a.setInMistakeBook(false);
        when(attemptMapper.selectById(5L)).thenReturn(a);
        when(questionMapper.selectById(10L)).thenReturn(question());
        MistakeBook existing = new MistakeBook(); existing.setId(99L);
        when(jdbcTemplate.query(anyString(), any(org.springframework.jdbc.core.ResultSetExtractor.class), any(), any(), any(), any(), any(), any(), any())).thenReturn(null);
        when(mistakeBookMapper.selectOne(any())).thenReturn(existing);
        PracticeVO.ToMistakeBook r = service.toMistakeBook(1L, 5L);
        assertTrue(r.getAlreadyExists());
        assertEquals(99L, r.getMistakeBookId());

    }

    @Test
    void toMistakeBookInsertsWithSource() {
        PracticeAttempt a = new PracticeAttempt();
        a.setId(5L); a.setUserId(1L); a.setQuestionId(10L);
        a.setUserAnswer("我的回答"); a.setMissedPoints("[\"参数校验\"]"); a.setInMistakeBook(false);
        when(attemptMapper.selectById(5L)).thenReturn(a);
        when(questionMapper.selectById(10L)).thenReturn(question());
        when(jdbcTemplate.query(anyString(), any(org.springframework.jdbc.core.ResultSetExtractor.class), any(), any(), any(), any(), any(), any(), any())).thenReturn(100L);
        PracticeVO.ToMistakeBook r = service.toMistakeBook(1L, 5L);
        assertFalse(r.getAlreadyExists());
        assertEquals(100L, r.getMistakeBookId());
    }

    @Test
    void analysisReadsCacheNoAiCall() {
        PracticeAttempt a = new PracticeAttempt();
        a.setId(5L); a.setUserId(1L); a.setQuestionId(10L);
        a.setAnalysis("缺陷分析"); a.setMissedPoints("[\"参数校验\"]");
        when(attemptMapper.selectById(5L)).thenReturn(a);
        when(questionMapper.selectById(10L)).thenReturn(question());
        PracticeVO.Analysis vo = service.analysis(1L, 5L);
        assertEquals("缺陷分析", vo.getAnalysis());
        assertNotNull(vo.getSuggestedAnswer());
        verifyNoInteractions(interViewAssistant);
    }

    @Test
    void parseQuestionsNewFormatWithKeyPoints() {
        InterviewGraphService svc = new InterviewGraphService(null, null,
                mock(org.springframework.ai.chat.model.ChatModel.class));
        String resp = "```json\n[{\"content\":\"什么是AOP?\",\"category\":\"Spring\",\"keywords\":\"aop\","
                + "\"keyPoints\":[\"动态代理\",\"切面\"],\"suggestedAnswer\":\"参考\"}]\n```";
        List<Question> qs = svc.parseQuestions(resp, Question.DifficultyLevel.BASIC);
        assertEquals(1, qs.size());
        assertEquals("spring", qs.get(0).getCategory());
        assertEquals(List.of("动态代理", "切面"), qs.get(0).getKeyPoints());
        assertEquals("参考", qs.get(0).getSuggestedAnswer());
    }

    @Test
    void parseQuestionsOldFormatStillWorks() {
        InterviewGraphService svc = new InterviewGraphService(null, null,
                mock(org.springframework.ai.chat.model.ChatModel.class));
        String resp = "[{\"content\":\"HashMap原理?\",\"category\":\"java\",\"keywords\":\"hashmap\"}]";
        List<Question> qs = svc.parseQuestions(resp, Question.DifficultyLevel.ADVANCED);
        assertEquals(1, qs.size());
        assertEquals("HashMap原理?", qs.get(0).getContent());
        assertTrue(qs.get(0).getKeyPoints().isEmpty());
    }
}

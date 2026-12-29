package com.muyulu.aijavainterviewer.service;
import com.muyulu.aijavainterviewer.assistant.InterViewAssistant;
import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import com.muyulu.aijavainterviewer.mapper.InterviewMessageMapper;
import com.muyulu.aijavainterviewer.mapper.InterviewReportMapper;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.service.impl.InterviewChatServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@ExtendWith(MockitoExtension.class)
class InterviewHistoryTest {
    @Mock InterViewAssistant interViewAssistant;
    @Mock UserService userService;
    @Mock StringRedisTemplate redisTemplate;
    @Mock ResumeService resumeService;
    @Mock InterviewGraphService interviewGraphService;
    @Mock InterviewMessageMapper interviewMessageMapper;
    @Mock InterviewReportMapper interviewReportMapper;
    @Mock HttpServletRequest request;
    @InjectMocks InterviewChatServiceImpl service;
    @Test void typeNormalization() {
        assertEquals("HR", InterviewChatServiceImpl.normalizeType("hr"));
        assertEquals("PRESSURE", InterviewChatServiceImpl.normalizeType("PRESSURE"));
        assertEquals("TECH", InterviewChatServiceImpl.normalizeType("unknown"));
        assertEquals("TECH", InterviewChatServiceImpl.normalizeType(null));
    }
    @Test void relayRounds() {
        assertEquals("TECH", InterviewChatServiceImpl.relayRound(0));
        assertEquals("TECH", InterviewChatServiceImpl.relayRound(2));
        assertEquals("HR", InterviewChatServiceImpl.relayRound(3));
        assertEquals("HR", InterviewChatServiceImpl.relayRound(5));
        assertEquals("PRESSURE", InterviewChatServiceImpl.relayRound(6));
        assertEquals("RELAY", InterviewChatServiceImpl.normalizeType("relay"));
    }
    @Test void personaDiffers() {
        assertTrue(InterviewChatServiceImpl.persona("HR").contains("HR面"));
        assertTrue(InterviewChatServiceImpl.persona("PRESSURE").contains("压力面"));
        assertTrue(InterviewChatServiceImpl.persona("TECH").contains("技术面"));
    }
}

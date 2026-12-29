package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.assistant.InterViewAssistant;
import com.muyulu.aijavainterviewer.common.exception.ResumeException;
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
class InterviewPoolFromCurrentTest {

    @Mock InterViewAssistant interViewAssistant;
    @Mock UserService userService;
    @Mock StringRedisTemplate redisTemplate;
    @Mock ResumeService resumeService;
    @Mock InterviewGraphService interviewGraphService;
    @Mock HttpServletRequest request;
    @InjectMocks InterviewChatServiceImpl service;

    @Test
    void generateFromCurrentWithoutResumeThrowsFriendly() {
        User user = new User();
        user.setId(1L);
        user.setResumeId(null);
        when(userService.getLoginUser(request)).thenReturn(user);
        ResumeException ex = assertThrows(ResumeException.class,
                () -> service.generateQuestionPoolFromCurrent(request, 5));
        assertTrue(ex.getMessage().contains("请先上传简历"));
        verifyNoInteractions(interviewGraphService);
    }

    @Test
    void startWithoutResumeThrowsFriendly() {
        User user = new User();
        user.setId(1L);
        when(userService.getLoginUser(request)).thenReturn(user);
        assertThrows(ResumeException.class, () -> service.startInterviewChat(request));
    }
}

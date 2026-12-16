package com.muyulu.aijavainterviewer.controller;

import com.muyulu.aijavainterviewer.assistant.InterViewAssistant;
import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminHealthAiTest {
    @Mock UserService userService;
    @Mock JdbcTemplate jdbcTemplate;
    @Mock StringRedisTemplate redisTemplate;
    @Mock InterViewAssistant assistant;
    @Mock HttpServletRequest request;
    AdminController controller;

    @BeforeEach
    void setUp() {
        controller = new AdminController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(controller, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(controller, "interViewAssistant", assistant);
        ReflectionTestUtils.setField(controller, "dashScopeApiKey", "sk-test");
        ReflectionTestUtils.setField(controller, "resumeStorageDir", System.getProperty("java.io.tmpdir"));
        User admin = new User(); admin.setId(9L); admin.setRole("ADMIN");
        when(userService.getLoginUser(request)).thenReturn(admin);
        lenient().when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(1);
        lenient().when(jdbcTemplate.queryForObject(anyString(), eq(Long.class))).thenReturn(317L);
        var factory = mock(org.springframework.data.redis.connection.RedisConnectionFactory.class);
        var conn = mock(org.springframework.data.redis.connection.RedisConnection.class);
        lenient().when(redisTemplate.getConnectionFactory()).thenReturn(factory);
        lenient().when(factory.getConnection()).thenReturn(conn);
        lenient().when(conn.ping()).thenReturn("PONG");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> aiItem(Result<?> r) {
        return ((List<Map<String, Object>>) r.getData()).stream()
                .filter(m -> String.valueOf(m.get("name")).startsWith("AI 接口")).findFirst().orElseThrow();
    }

    @Test
    void aiHealthRealCallThenCachedThenForce() {
        when(assistant.chatOnce(eq("health_check"), eq(9L), anyString(), anyString())).thenReturn("ok");
        var first = aiItem(controller.health(request, false));
        assertEquals("正常", first.get("state"));
        assertNotNull(first.get("durationMs"));
        assertTrue(String.valueOf(first.get("detail")).contains("真实调用"));

        var second = aiItem(controller.health(request, false));
        assertEquals(Boolean.TRUE, second.get("cached"), "60秒内应复用缓存不真调");
        verify(assistant, times(1)).chatOnce(anyString(), any(), anyString(), anyString());

        aiItem(controller.health(request, true));
        verify(assistant, times(2)).chatOnce(anyString(), any(), anyString(), anyString());
    }

    @Test
    void aiHealthFailureShowsRedWithReason() {
        when(assistant.chatOnce(anyString(), any(), anyString(), anyString()))
                .thenThrow(new RuntimeException("401 invalid api key"));
        var ai = aiItem(controller.health(request, true));
        assertEquals("故障", ai.get("state"));
        assertTrue(String.valueOf(ai.get("detail")).contains("401"));
    }
}

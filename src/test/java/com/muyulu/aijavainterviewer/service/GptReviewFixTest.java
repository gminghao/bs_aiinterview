package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** GPT 全量复审修复：token 上限 fail-closed 等。 */
class GptReviewFixTest {

    private TokenLimitService serviceWith(JdbcTemplate jdbc) throws Exception {
        TokenLimitService svc = new TokenLimitService();
        var f = TokenLimitService.class.getDeclaredField("jdbcTemplate");
        f.setAccessible(true);
        f.set(svc, jdbc);
        return svc;
    }

    @Test void tokenLimitConfigReadFailureFailClosed() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), eq(String.class), any(Object[].class)))
                .thenThrow(new RuntimeException("db down"));
        TokenLimitService svc = serviceWith(jdbc);
        BusinessException e = assertThrows(BusinessException.class, () -> svc.check("interview_stream", 1L));
        assertEquals(503, e.getCode());
    }

    @Test void tokenLimitUsageQueryFailureFailClosedWhenEnabled() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), eq(String.class), any(Object[].class)))
                .thenReturn(List.of("{\"dailyLimit\":1000}"));
        when(jdbc.queryForObject(anyString(), eq(Long.class)))
                .thenThrow(new RuntimeException("db down"));
        TokenLimitService svc = serviceWith(jdbc);
        BusinessException e = assertThrows(BusinessException.class, () -> svc.check("interview_stream", 1L));
        assertEquals(503, e.getCode());
    }

    @Test void tokenLimitUnconfiguredIsUnlimited() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), eq(String.class), any(Object[].class)))
                .thenReturn(List.of());
        TokenLimitService svc = serviceWith(jdbc);
        svc.check("interview_stream", 1L); // 不抛
        verify(jdbc, never()).queryForObject(anyString(), eq(Long.class));
    }

    @Test void tokenLimitReachedRejects() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), eq(String.class), any(Object[].class)))
                .thenReturn(List.of("{\"dailyLimit\":100}"));
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(100L);
        TokenLimitService svc = serviceWith(jdbc);
        BusinessException e = assertThrows(BusinessException.class, () -> svc.check("interview_stream", 1L));
        assertEquals(429, e.getCode());
    }
}

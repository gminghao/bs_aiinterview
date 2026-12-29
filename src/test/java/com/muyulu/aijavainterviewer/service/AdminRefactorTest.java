package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.common.exception.UserException;
import com.muyulu.aijavainterviewer.mapper.UserMapper;
import com.muyulu.aijavainterviewer.model.dto.UserLoginDto;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminRefactorTest {

    @Test
    void scoringCapsSingleAnswer() {
        var rule = PromptConfigService.ScoringRule.defaults();
        assertEquals(30, rule.apply(90, 1), "只答1题AI给90也应封顶30");
        assertTrue(rule.apply(60, 9) >= 60, "答满9题不应被封顶压低");
        assertTrue(rule.apply(90, 3) < 90, "完成度不足应拉低分数");
        assertEquals(0, rule.apply(90, 0) <= 30 ? 0 : 1);
    }

    @Test
    void scoringParsesConfig() {
        var rule = PromptConfigService.ScoringRule.parse(
                "{\"completionWeight\":50,\"singleAnswerCap\":20,\"noAnswerNoReport\":false,\"expectedAnswers\":6}");
        assertEquals(50, rule.completionWeight());
        assertEquals(20, rule.apply(100, 1));
        assertFalse(rule.noAnswerNoReport());
        assertEquals(PromptConfigService.ScoringRule.defaults(), PromptConfigService.ScoringRule.parse("不是JSON"));
    }

    @Mock JdbcTemplate jdbcTemplate;
    @InjectMocks PromptConfigService promptService;

    @Test
    void promptSaveCreatesVersionAndRollback() {
        when(jdbcTemplate.queryForList(anyString(), eq(Integer.class), any()))
                .thenReturn(List.of(), List.of(2));
        int v = promptService.save(PromptConfigService.KEY_TECH, "新提示词", "admin");
        assertEquals(2, v);
        verify(jdbcTemplate).update(contains("insert into prompt_config_version"), any(), eq(2), eq("新提示词"), eq("admin"));

        when(jdbcTemplate.queryForList(anyString(), eq(String.class), any(), any()))
                .thenReturn(List.of("旧提示词"));
        int v2 = promptService.rollback(PromptConfigService.KEY_TECH, 5L, "admin");
        assertEquals(3, v2);
    }

    @Test
    void promptGetFallsBackToDefault() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), any())).thenReturn(List.of());
        assertTrue(promptService.get(PromptConfigService.KEY_HR).contains("HR面"));
    }

    @Mock UserMapper userMapper;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks UserServiceImpl userService;

    @Test
    void disabledUserCannotLogin() {
        User u = new User();
        u.setId(1L); u.setUsername("x"); u.setUserAccount("x"); u.setPassword("hash"); u.setStatus("DISABLED");
        when(userMapper.selectOne(any())).thenReturn(u);
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
        ReflectionTestUtils.setField(userService, "userMapper", userMapper);
        UserException e = assertThrows(UserException.class,
                () -> userService.login(new UserLoginDto("x", "pw"), null));
        assertTrue(e.getMessage().contains("禁用"));
    }
}

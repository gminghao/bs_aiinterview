package com.muyulu.aijavainterviewer.controller;

import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminCreateUserTest {

    @Mock JdbcTemplate jdbcTemplate;
    @Mock UserService userService;

    private AdminController controller(User loginUser) {
        AdminController c = new AdminController();
        ReflectionTestUtils.setField(c, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(c, "userService", userService);
        when(userService.getLoginUser(any())).thenReturn(loginUser);
        return c;
    }

    private User user(String role) {
        User u = new User();
        u.setId(1L); u.setUsername("admin"); u.setRole(role);
        return u;
    }

    @Test
    void validateRejectsBlankAndShortPassword() {
        assertThrows(ResumeException.class, () -> AdminController.validateNewUser(
                Map.of("username", " ", "userAccount", "a", "password", "12345678")));
        assertThrows(ResumeException.class, () -> AdminController.validateNewUser(
                Map.of("username", "n", "userAccount", "a", "password", "123")));
        var in = AdminController.validateNewUser(
                Map.of("username", " n ", "userAccount", " a ", "password", "12345678", "role", "ADMIN"));
        assertEquals("n", in.get("username"));
        assertEquals("ADMIN", in.get("role"));
        // role 严格白名单：非法值报错，不再静默降级 USER
        assertThrows(ResumeException.class, () -> AdminController.validateNewUser(
                Map.of("username", "n", "userAccount", "a", "password", "12345678", "role", "X")));
    }

    @Test
    void nonAdminCannotCreate() {
        AdminController c = controller(user("USER"));
        ResumeException e = assertThrows(ResumeException.class, () -> c.createUser(
                Map.of("username", "n", "userAccount", "a", "password", "12345678"), null));
        assertEquals(40301, e.getCode());
        verify(userService, never()).save(any());
    }

    @Test
    void duplicateAccountRejected() {
        AdminController c = controller(user("ADMIN"));
        when(jdbcTemplate.queryForObject(contains("useraccount"), eq(Long.class), eq("dup"))).thenReturn(1L);
        ResumeException e = assertThrows(ResumeException.class, () -> c.createUser(
                Map.of("username", "n", "userAccount", "dup", "password", "12345678"), null));
        assertTrue(e.getMessage().contains("账号已存在"));
        verify(userService, never()).save(any());
    }

    @Test
    void createsUserWithBcryptPassword() {
        AdminController c = controller(user("ADMIN"));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), anyString())).thenReturn(0L);
        c.createUser(Map.of("username", "新人", "userAccount", "new1", "password", "secret123", "role", "USER"), null);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userService).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("新人", saved.getUsername());
        assertEquals("new1", saved.getUserAccount());
        assertEquals("USER", saved.getRole());
        assertEquals("ENABLED", saved.getStatus());
        assertNotEquals("secret123", saved.getPassword());
        assertTrue(new BCryptPasswordEncoder().matches("secret123", saved.getPassword()));
    }
}

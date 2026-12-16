package com.muyulu.aijavainterviewer.controller;

import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AdminValidateTest {
    @Test void nullBodyAndNullFields() {
        assertThrows(ResumeException.class, () -> AdminController.validateNewUser(null));
        Map<String, String> m = new HashMap<>();
        m.put("username", null); m.put("userAccount", null); m.put("password", null);
        assertThrows(ResumeException.class, () -> AdminController.validateNewUser(m));
    }

    @Test void roleWhitelist() {
        Map<String, String> base = new HashMap<>(Map.of(
                "username", "u1", "userAccount", "a1", "password", "password123"));
        assertEquals("USER", AdminController.validateNewUser(base).get("role"));
        base.put("role", "ADMIN");
        assertEquals("ADMIN", AdminController.validateNewUser(base).get("role"));
        base.put("role", "SUPERUSER");
        assertThrows(ResumeException.class, () -> AdminController.validateNewUser(base));
    }

    @Test void passwordUtf8ByteLimit() {
        Map<String, String> m = new HashMap<>(Map.of(
                "username", "u1", "userAccount", "a1",
                "password", "密".repeat(25))); // 25*3=75 字节 > 72
        assertThrows(ResumeException.class, () -> AdminController.validateNewUser(m));
        m.put("password", "密".repeat(24)); // 72 字节整
        assertEquals("USER", AdminController.validateNewUser(m).get("role"));
    }
}

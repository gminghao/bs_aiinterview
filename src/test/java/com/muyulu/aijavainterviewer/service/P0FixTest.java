package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.common.exception.BusinessException;
import com.muyulu.aijavainterviewer.config.SecretValidator;
import com.muyulu.aijavainterviewer.model.dto.UserDto;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class P0FixTest {
    @Test void clamp() {
        assertEquals(30, TokenLimitService.clampQuestionCount(999, 20));
        assertEquals(20, TokenLimitService.clampQuestionCount(null, 20));
        assertEquals(20, TokenLimitService.clampQuestionCount(0, 20));
        assertEquals(5, TokenLimitService.clampQuestionCount(5, 20));
    }
    @Test void length() {
        assertThrows(BusinessException.class, () -> TokenLimitService.checkLength("回答", "x".repeat(5001), 5000));
        TokenLimitService.checkLength("回答", "x".repeat(5000), 5000);
    }
    @Test void secret() {
        assertThrows(IllegalStateException.class, () -> SecretValidator.requireStrong("JWT_SECRET", "change-me-please-123456789012345", 32));
        assertThrows(IllegalStateException.class, () -> SecretValidator.requireStrong("JWT_SECRET", "", 32));
        SecretValidator.requireStrong("JWT_SECRET", "x".repeat(64), 32);
    }
    @Test void passwordMin8() throws Exception {
        var size = UserDto.class.getDeclaredField("password").getAnnotation(jakarta.validation.constraints.Size.class);
        assertEquals(8, size.min()); assertEquals(64, size.max());
    }
}

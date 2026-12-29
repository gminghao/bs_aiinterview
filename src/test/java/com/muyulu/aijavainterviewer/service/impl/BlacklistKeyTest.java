package com.muyulu.aijavainterviewer.service.impl;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlacklistKeyTest {
    @Test void keyIsSha256NotRawToken() {
        String token = "header.payload.signature";
        String key = UserServiceImpl.blacklistKey(token);
        assertTrue(key.startsWith("token:blacklist:"));
        assertFalse(key.contains(token));
        assertEquals("token:blacklist:".length() + 64, key.length());
        assertEquals(key, UserServiceImpl.blacklistKey(token));
        assertNotEquals(key, UserServiceImpl.blacklistKey(token + "x"));
    }
}

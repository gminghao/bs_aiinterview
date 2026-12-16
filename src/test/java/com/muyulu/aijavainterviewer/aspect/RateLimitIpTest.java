package com.muyulu.aijavainterviewer.aspect;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RateLimitIpTest {
    @Test void validIp() {
        assertTrue(RateLimitAspect.isValidIp("127.0.0.1"));
        assertTrue(RateLimitAspect.isValidIp("203.0.113.9"));
        assertTrue(RateLimitAspect.isValidIp("::1"));
        assertFalse(RateLimitAspect.isValidIp("999.1.1.1"));
        assertFalse(RateLimitAspect.isValidIp("1.2.3"));
        assertFalse(RateLimitAspect.isValidIp("unknown"));
        assertFalse(RateLimitAspect.isValidIp(""));
        assertFalse(RateLimitAspect.isValidIp(null));
        assertFalse(RateLimitAspect.isValidIp("evil.com"));
        assertFalse(RateLimitAspect.isValidIp("1.2.3.4; DROP"));
    }
}

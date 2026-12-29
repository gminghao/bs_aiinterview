package com.muyulu.aijavainterviewer.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 启动拒绝空/默认密钥，避免漏配环境变量时以已知密钥运行。Redis 仅绑本机且未设 requirepass，空密码允许；一旦设置不得为默认值。 */
@Component
public class SecretValidator {
    @Value("${jwt.secret:}") private String jwtSecret;
    @Value("${spring.datasource.password:}") private String dbPassword;
    @Value("${spring.data.redis.password:}") private String redisPassword;

    @PostConstruct
    public void validate() {
        requireStrong("JWT_SECRET", jwtSecret, 32);
        requireStrong("DB_PASSWORD", dbPassword, 1);
        if (redisPassword != null && !redisPassword.isBlank()) requireStrong("REDIS_PASSWORD", redisPassword, 1);
    }
    public static void requireStrong(String name, String v, int minLen) {
        if (v == null || v.isBlank() || v.contains("change-me") || v.length() < minLen)
            throw new IllegalStateException(name + " 未配置或为默认值，拒绝启动（请通过环境变量设置）");
    }
}

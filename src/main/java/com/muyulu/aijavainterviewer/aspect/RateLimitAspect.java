package com.muyulu.aijavainterviewer.aspect;

import com.muyulu.aijavainterviewer.common.annotation.RateLimit;
import com.muyulu.aijavainterviewer.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

/**
 * 限流切面
 * 基于 Redisson RRateLimiter 实现令牌桶限流
 */
@Slf4j
@Aspect
@Component
public class RateLimitAspect {

    @Autowired
    private RedissonClient redissonClient;

    private static final String RATE_LIMIT_KEY_PREFIX = "rate_limit:v2:";

    @Around("@annotation(com.muyulu.aijavainterviewer.common.annotation.RateLimit)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RateLimit rateLimit = method.getAnnotation(RateLimit.class);

        if (rateLimit == null) {
            return joinPoint.proceed();
        }

        // 构建限流器 Key
        String key = buildRateLimitKey(rateLimit, method) + ":c" + rateLimit.capacity() + "r" + rateLimit.rate(); // 额度变更自动换新限流器

        boolean acquired;
        try {
            RRateLimiter rateLimiter = redissonClient.getRateLimiter(key);
            if (!rateLimiter.isExists()) {
                rateLimiter.trySetRate(
                    RateType.OVERALL,
                    rateLimit.capacity(),
                    rateLimit.rate(),
                    RateIntervalUnit.MINUTES
                );
                log.info("初始化限流器: key={}, capacity={} per {}min", key, rateLimit.capacity(), rateLimit.rate());
            }
            acquired = rateLimiter.tryAcquire(1);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            // Redis 异常明确 503，不静默放行（限流失效）也不裸抛堆栈 500
            log.error("限流 Redis 异常 key={}: {}", key, e.getMessage());
            throw new BusinessException(503, "服务繁忙，请稍后重试");
        }

        if (!acquired) {
            log.warn("限流触发: key={}, message={}", key, rateLimit.message());
            throw new BusinessException(429, rateLimit.message());
        }

        // 执行目标方法
        return joinPoint.proceed();
    }

    /**
     * 构建限流器 Key
     */
    private String buildRateLimitKey(RateLimit rateLimit, Method method) {
        String name = rateLimit.name();
        if (name.isEmpty()) {
            name = method.getDeclaringClass().getSimpleName() + "." + method.getName();
        }

        String suffix = "";
        switch (rateLimit.limitType()) {
            case USER -> {
                // 用户级别限流：从请求属性中获取 userId
                ServletRequestAttributes attributes = 
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                if (attributes != null) {
                    HttpServletRequest request = attributes.getRequest();
                    Object userId = request.getAttribute("userId");
                    suffix = userId != null ? ":user:" + userId : ":ip:" + getClientIp(request);
                }
            }
            case IP -> {
                // IP 级别限流：获取客户端 IP
                ServletRequestAttributes attributes = 
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                if (attributes != null) {
                    HttpServletRequest request = attributes.getRequest();
                    String ip = getClientIp(request);
                    suffix = ":ip:" + ip;
                }
            }
            case GLOBAL -> {
                // 全局限流：不添加后缀
                suffix = ":global";
            }
        }

        return RATE_LIMIT_KEY_PREFIX + name + suffix;
    }

    /**
     * 获取客户端真实 IP
     */
    private String getClientIp(HttpServletRequest request) {
        // 只信任本机反代(127.0.0.1/::1)的转发头；内网段来源一律不信任，防伪造 X-Real-IP 绕限流。
        // 注意容器部署下 remoteAddr 为网桥网关，IP 维度会退化为共享桶（USER 维度不受影响），见验收报告。
        String remote = request.getRemoteAddr();
        boolean trustedProxy = "127.0.0.1".equals(remote) || "::1".equals(remote)
                || "0:0:0:0:0:0:0:1".equals(remote);
        if (!trustedProxy) return remote;
        String ip = request.getHeader("X-Real-IP");
        if (!isValidIp(ip)) {
            String xff = request.getHeader("X-Forwarded-For");
            ip = null;
            if (xff != null && !xff.isBlank()) {
                String[] parts = xff.split(",");
                String last = parts[parts.length - 1].trim(); // 末段为反代追加的真实 IP，首段可伪造
                if (isValidIp(last)) ip = last;
            }
        }
        return ip == null ? remote : ip.trim();
    }

    /** IP 格式校验：IPv4 四段 0-255，或含冒号的 IPv6 字面量（仅十六进制/冒号/点）。 */
    static boolean isValidIp(String ip) {
        if (ip == null) return false;
        String v = ip.trim();
        if (v.isEmpty() || "unknown".equalsIgnoreCase(v)) return false;
        if (v.contains(":")) return v.matches("[0-9a-fA-F:.]+") && v.length() <= 45;
        String[] parts = v.split("\\.");
        if (parts.length != 4) return false;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3 || !part.chars().allMatch(Character::isDigit)) return false;
            if (Integer.parseInt(part) > 255) return false;
        }
        return true;
    }
}

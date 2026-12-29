package com.muyulu.aijavainterviewer.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.muyulu.aijavainterviewer.common.exception.UserException;
import com.muyulu.aijavainterviewer.mapper.UserMapper;
import com.muyulu.aijavainterviewer.model.dto.UserDto;
import com.muyulu.aijavainterviewer.model.dto.UserLoginDto;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.model.vo.UserLoginVo;
import com.muyulu.aijavainterviewer.service.UserService;
import com.muyulu.aijavainterviewer.common.util.JwtUtil;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService  {

    @Resource
    private PasswordEncoder passwordEncoder;
    @Resource
    private UserMapper userMapper;
    @Resource
    private JwtUtil jwtUtil;
    @Autowired
    private StringRedisTemplate redisTemplate;

    private static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";

    /** 黑名单 key 只存 token 的 SHA-256，Redis 里不落 token 原文。 */
    static String blacklistKey(String token) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return TOKEN_BLACKLIST_PREFIX + java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public User register(UserDto request) {
        if (request == null || request.username() == null || request.username().isBlank()
                || request.userAccount() == null || request.userAccount().isBlank())
            throw new UserException(40001, "请填写昵称和账号");
        if (request.password() == null || request.password().length() < 8 || request.password().length() > 64
                || request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new UserException(40001, "密码需为 8-64 位（UTF-8 不超过 72 字节，BCrypt 上限）");
        // username 与 userAccount 都预查（登录按 userAccount 查，漏查会撞唯一约束裸抛）
        if (userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, request.username())) != null
                || userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUserAccount, request.userAccount())) != null) {
            throw UserException.alreadyExists();
        }
        User user = new User();
        user.setUsername(request.username());
        user.setUserAccount(request.userAccount());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("USER");
        user.setStatus("ENABLED");
        try {
            userMapper.insert(user);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw UserException.alreadyExists();
        }
        return user;
    }

    public UserLoginVo login(UserLoginDto userDto, HttpServletRequest request) {
        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<User>()
                .eq(User::getUserAccount, userDto.userAccount());

        User user = userMapper.selectOne(query);
        // 统一报错防账号枚举；用户不存在也跑一次 BCrypt 拉平耗时
        boolean ok = passwordEncoder.matches(userDto.password(),
                user == null ? "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy" : user.getPassword());
        if (user == null || !ok) {
            throw new UserException(40003, "用户名或密码错误");
        }
        if ("DISABLED".equals(user.getStatus())) {
            throw new UserException(40303, "账号已被管理员禁用，请联系管理员");
        }
        
        // 生成 JWT Token
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getTokenVersion() == null ? 0 : user.getTokenVersion());
        
        // 构造返回对象
        UserLoginVo loginVo = new UserLoginVo();
        loginVo.setId(user.getId());
        loginVo.setUsername(user.getUsername());
        loginVo.setUserAccount(user.getUserAccount());
        loginVo.setToken(token);
        loginVo.setRole(user.getRole() == null ? "USER" : user.getRole());

        log.info("用户登录成功，用户ID: {}", user.getId());
        return loginVo;
    }

    @Override
    public void logout(HttpServletRequest request) {
        // 获取 Token
        String token = extractToken(request);
        if (token == null) {
            throw UserException.notLogin();
        }
        
        // 获取当前用户信息
        Object userIdObj = request.getAttribute("userId");
        if (userIdObj == null) {
            throw UserException.notLogin();
        }
        
        Long userId = (Long) userIdObj;
        
        // 将 Token 加入黑名单（Redis）
        // 过期时间设置为 Token 的剩余有效时间
        Long expiration = jwtUtil.getExpirationFromToken(token);
        if (expiration != null && expiration > 0) {
            String blacklistKey = blacklistKey(token);
            redisTemplate.opsForValue().set(
                blacklistKey, 
                String.valueOf(userId), 
                expiration, 
                TimeUnit.MILLISECONDS
            );
        }
        
        log.info("用户退出登录，用户ID: {}", userId);
    }
    
    /**
     * 从请求头中提取 Token
     */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    /**
     * 检查 Token 是否在黑名单中
     */
    public boolean isTokenBlacklisted(String token) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey(token)));
    }

    /**
     * 获取当前登录用户
     * @param request
     * @return
     */
    public User getLoginUser(HttpServletRequest request) {
        // 从请求属性中获取用户ID(由 JWT 过滤器设置)
        Object userIdObj = request.getAttribute("userId");
        if (userIdObj == null) {
            throw UserException.notLogin();
        }
        
        Long userId = (Long) userIdObj;
        User user = this.getById(userId);
        if (user == null) {
            throw UserException.notFound();
        }
        
        return user;
    }
}

package com.muyulu.aijavainterviewer.controller;

import com.muyulu.aijavainterviewer.common.annotation.RequireLogin;
import com.muyulu.aijavainterviewer.model.dto.UserDto;
import com.muyulu.aijavainterviewer.model.dto.UserLoginDto;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.model.vo.UserLoginVo;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    private UserService userService;

    @PostMapping("/register")
    public Result<java.util.Map<String, Object>> register(@Valid @RequestBody UserDto request) {
        User user = userService.register(request);
        // 不直接返回 User 实体，避免把 BCrypt 密码哈希序列化给前端
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        data.put("userAccount", user.getUserAccount());
        return Result.success("注册成功", data);
    }

    @PostMapping("/login")
    public Result<UserLoginVo> login(@Valid @RequestBody UserLoginDto userDto, HttpServletRequest request) {
        UserLoginVo loginVo = userService.login(userDto, request);
        return Result.success("登录成功", loginVo);
    }
    
    /**
     * 用户退出登录
     */
    @PostMapping("/logout")
    @RequireLogin
    public Result<Void> logout(HttpServletRequest request) {
        userService.logout(request);
        return Result.success("退出登录成功", null);
    }
}

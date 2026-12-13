package com.muyulu.aijavainterviewer.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.common.annotation.RequireLogin;
import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import com.muyulu.aijavainterviewer.mapper.InterviewMessageMapper;
import com.muyulu.aijavainterviewer.mapper.InterviewReportMapper;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.service.InterviewChatService;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.*;

@RestController
@RequestMapping("/admin")
public class AdminController {
    @Resource private UserService userService;
    @Resource private InterviewChatService interviewChatService;
    @Resource private InterviewReportMapper interviewReportMapper;
    @Resource private InterviewMessageMapper interviewMessageMapper;
    @Resource private JdbcTemplate jdbcTemplate;

    private void requireAdmin(HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        if (!"ADMIN".equals(u.getRole())) throw new ResumeException(40301, "需要管理员权限");
    }

    @GetMapping("/stats") @RequireLogin
    public Result<?> stats(HttpServletRequest request) {
        requireAdmin(request);
        Map<String, Object> m = new HashMap<>();
        m.put("userCount", userService.count());
        m.put("interviewCount", interviewChatService.count());
        m.put("reportCount", interviewReportMapper.selectCount(null));
        m.put("messageCount", interviewMessageMapper.selectCount(null));
        m.put("resumeCount", jdbcTemplate.queryForObject("select count(*) from resumes", Long.class));
        m.put("usersWithResume", jdbcTemplate.queryForObject("select count(distinct user_id) from resumes where user_id is not null", Long.class));
        m.put("finishedCount", jdbcTemplate.queryForObject("select count(*) from interview_chat where status='FINISHED'", Long.class));
        return Result.success(m);
    }

    @GetMapping("/users") @RequireLogin
    public Result<?> users(HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(userService.list().stream().map(u -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", u.getId()); m.put("username", u.getUsername());
            m.put("userAccount", u.getUserAccount()); m.put("role", u.getRole() == null ? "USER" : u.getRole());
            m.put("hasResume", u.getResumeId() != null);
            return m;
        }).toList());
    }

    @GetMapping("/documents") @RequireLogin
    public Result<?> documents(HttpServletRequest request) throws Exception {
        requireAdmin(request);
        List<Map<String, Object>> docs = new ArrayList<>();
        var res = new org.springframework.core.io.support.PathMatchingResourcePatternResolver()
                .getResources("classpath:document/**/*.md");
        for (var r : res) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", r.getFilename());
            m.put("size", r.contentLength());
            docs.add(m);
        }
        docs.sort(Comparator.comparing(m -> String.valueOf(m.get("name"))));
        return Result.success(docs);
    }

    @GetMapping("/prompt") @RequireLogin
    public Result<?> getPrompt(HttpServletRequest request) {
        requireAdmin(request);
        String content = jdbcTemplate.queryForObject(
                "select content from prompt_config where config_key='interviewer_extra'", String.class);
        return Result.success(content == null ? "" : content);
    }

    @PutMapping("/prompt") @RequireLogin
    public Result<?> savePrompt(@RequestBody Map<String, String> body, HttpServletRequest request) {
        requireAdmin(request);
        jdbcTemplate.update("update prompt_config set content=?, updated_time=now() where config_key='interviewer_extra'",
                body.getOrDefault("content", ""));
        return Result.success("已保存，下一场面试生效");
    }

    @PatchMapping("/users/{id}/role") @RequireLogin
    public Result<?> setRole(@PathVariable Long id, @RequestBody Map<String,String> body, HttpServletRequest request) {
        requireAdmin(request);
        String role = "ADMIN".equals(body.get("role")) ? "ADMIN" : "USER";
        jdbcTemplate.update("update users set role=? where id=?", role, id);
        return Result.success("已更新角色");
    }
    @DeleteMapping("/users/{id}") @RequireLogin
    public Result<?> deleteUser(@PathVariable Long id, HttpServletRequest request) {
        requireAdmin(request);
        User me = userService.getLoginUser(request);
        if (me.getId().equals(id)) throw new ResumeException(40302, "不能删除自己");
        jdbcTemplate.update("delete from users where id=?", id);
        return Result.success("已删除用户");
    }
    @PostMapping("/users/{id}/reset-password") @RequireLogin
    public Result<?> resetPassword(@PathVariable Long id, HttpServletRequest request) {
        requireAdmin(request);
        String hash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("12345678");
        jdbcTemplate.update("update users set password=? where id=?", hash, id);
        return Result.success("密码已重置为 12345678");
    }

    @GetMapping("/records") @RequireLogin
    public Result<?> records(HttpServletRequest request) {
        requireAdmin(request);
        return Result.success(jdbcTemplate.queryForList(
          "select c.chat_id as id, u.username, c.interview_type as type, c.status, c.message_count as messages, c.created_time as time, r.overall_score as score from interview_chat c left join users u on u.id=c.user_id left join interview_report r on r.chat_id=c.chat_id order by c.chat_id desc limit 50"));
    }
}

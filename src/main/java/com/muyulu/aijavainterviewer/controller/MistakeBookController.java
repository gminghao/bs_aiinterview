package com.muyulu.aijavainterviewer.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.common.annotation.RequireLogin;
import com.muyulu.aijavainterviewer.model.dto.MistakeBookDto;
import com.muyulu.aijavainterviewer.model.dto.TextBodyRequest;
import com.muyulu.aijavainterviewer.model.entity.MistakeBook;
import com.muyulu.aijavainterviewer.service.MistakeBookService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;


/**
 * 错题本控制器
 */
@RestController
@RequestMapping("/mistake-book")

public class MistakeBookController {

    @Resource
    private MistakeBookService mistakeBookService;

    /**
     * 添加错题
     */
    @PostMapping("/add")
    @RequireLogin
    public Result<Void> addQuestion(@RequestAttribute("userId") Long userId,
                                    @Valid @RequestBody TextBodyRequest body) {
        String questionContent = body == null ? null : body.firstText();
        if (questionContent == null || questionContent.isBlank())
            throw new com.muyulu.aijavainterviewer.common.exception.BusinessException(400, "问题内容不能为空");
        com.muyulu.aijavainterviewer.service.TokenLimitService.checkLength("问题内容", questionContent, 5000);
        mistakeBookService.insertQuestion(userId, questionContent);
        return Result.success("添加错题成功", null);
    }

    /**
     * 删除错题
     */
    @DeleteMapping("/delete")
    @RequireLogin
    public Result<Void> deleteLatestQuestion(@RequestAttribute("userId") Long userId, @Valid @RequestBody MistakeBookDto dto) {
        mistakeBookService.deleteQuestion(userId, dto.getMistakeBookId());
        return Result.success("删除成功", null);
    }

    /**
     * 获取用户的错题列表（分页）
     */
    @GetMapping("/list")
    @RequireLogin
    public Result<Page<MistakeBook>> listQuestions(
            @RequestAttribute("userId") Long userId,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        Page<MistakeBook> page = mistakeBookService.listQuestions(userId,
                Math.max(1, pageNum), Math.min(100, Math.max(1, pageSize)));
        return Result.success("获取成功", page);
    }

    /**
     * 为最新的错题添加用户答案
     */
    @PostMapping("/add-answer")
    @RequireLogin
    public Result<Void> addUserAnswer(@RequestAttribute("userId") Long userId, @Valid @RequestBody TextBodyRequest body) {
        com.muyulu.aijavainterviewer.service.TokenLimitService.checkLength("答案", body == null ? null : body.firstText(), 5000);
        mistakeBookService.addUserAnswer(userId, body == null ? null : body.firstText(),
                body == null ? null : body.mistakeBookId());
        return Result.success("添加答案成功", null);
    }
}

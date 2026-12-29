package com.muyulu.aijavainterviewer.controller;

import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.common.annotation.RateLimit;
import com.muyulu.aijavainterviewer.common.annotation.RequireLogin;
import com.muyulu.aijavainterviewer.model.dto.PracticeAttemptRequest;
import com.muyulu.aijavainterviewer.model.vo.PracticeVO;
import com.muyulu.aijavainterviewer.service.PracticeService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/** 练习：生成题库落库、逐题判题、AI 助手分析（读缓存）、错题自选纳入。 */
@RestController
@RequestMapping("/practice")
public class PracticeController {

    @Resource
    private PracticeService practiceService;

    @PostMapping("/pool/generate")
    @RequireLogin
    @RateLimit(name = "generate_question_pool", capacity = 5, rate = 1,
            limitType = RateLimit.LimitType.USER, message = "题库生成过于频繁，请稍后再试")
    public Result<PracticeVO.Pool> generate(@RequestAttribute("userId") Long userId,
                                            @RequestParam(value = "questionCount", defaultValue = "12") Integer questionCount) {
        return Result.success("生成成功", practiceService.generatePool(userId, questionCount));
    }

    @GetMapping("/pool/current")
    @RequireLogin
    public Result<PracticeVO.Pool> current(@RequestAttribute("userId") Long userId) {
        return Result.success("获取成功", practiceService.currentPool(userId));
    }

    @PostMapping("/attempt")
    @RequireLogin
    @RateLimit(name = "practice_attempt", capacity = 30, rate = 10,
            limitType = RateLimit.LimitType.USER, message = "提交过于频繁，请稍后再试")
    public Result<PracticeVO.JudgeResult> attempt(@RequestAttribute("userId") Long userId,
                                                  @RequestBody PracticeAttemptRequest req) {
        com.muyulu.aijavainterviewer.service.TokenLimitService.checkLength("回答", req == null ? null : req.getUserAnswer(), 5000);
        return Result.success("判题完成", practiceService.submitAttempt(userId, req.getQuestionId(), req.getUserAnswer()));
    }

    @GetMapping("/attempt/{attemptId}/analysis")
    @RequireLogin
    public Result<PracticeVO.Analysis> analysis(@RequestAttribute("userId") Long userId,
                                                @PathVariable Long attemptId) {
        return Result.success("获取成功", practiceService.analysis(userId, attemptId));
    }

    @PostMapping("/attempt/{attemptId}/to-mistake-book")
    @RequireLogin
    public Result<PracticeVO.ToMistakeBook> toMistakeBook(@RequestAttribute("userId") Long userId,
                                                          @PathVariable Long attemptId) {
        return Result.success("已纳入错题本", practiceService.toMistakeBook(userId, attemptId));
    }
}

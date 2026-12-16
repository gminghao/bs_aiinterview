package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.model.vo.PracticeVO;

public interface PracticeService {
    PracticeVO.Pool generatePool(Long userId, Integer questionCount);
    PracticeVO.Pool currentPool(Long userId);
    PracticeVO.JudgeResult submitAttempt(Long userId, Long questionId, String userAnswer);
    PracticeVO.Analysis analysis(Long userId, Long attemptId);
    PracticeVO.ToMistakeBook toMistakeBook(Long userId, Long attemptId);
}

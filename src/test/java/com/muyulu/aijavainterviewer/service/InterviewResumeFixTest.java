package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.service.impl.InterviewChatServiceImpl;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InterviewResumeFixTest {
    @Test void antiRepeatWhenPriorAi() {
        String s = InterviewChatServiceImpl.antiRepeatInstruction(true, true);
        assertTrue(s.contains("禁止重新开场白"));
        assertTrue(s.contains("切页中断"));
        assertTrue(s.contains("基于候选人刚才的回答"));
    }
    @Test void noInstructionWithoutPrior() {
        assertEquals("", InterviewChatServiceImpl.antiRepeatInstruction(false, false));
    }
}

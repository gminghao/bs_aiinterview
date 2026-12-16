package com.muyulu.aijavainterviewer.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 正文走 JSON body，避免进 URL/日志。字段按接口取用。 */
public record TextBodyRequest(
        @Size(max = 5000, message = "内容过长，最多 5000 字") String userInput,
        @Size(max = 5000, message = "内容过长，最多 5000 字") String questionContent,
        @Size(max = 5000, message = "内容过长，最多 5000 字") String userAnswer,
        @Size(max = 2000, message = "内容过长，最多 2000 字") String topics,
        Long mistakeBookId
) {
    public String firstText() {
        if (userInput != null) return userInput;
        if (questionContent != null) return questionContent;
        if (userAnswer != null) return userAnswer;
        return topics;
    }
}

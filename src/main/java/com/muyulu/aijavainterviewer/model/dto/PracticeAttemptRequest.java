package com.muyulu.aijavainterviewer.model.dto;
import lombok.Data;
@Data
public class PracticeAttemptRequest {
    private Long questionId;
    private String userAnswer;
}

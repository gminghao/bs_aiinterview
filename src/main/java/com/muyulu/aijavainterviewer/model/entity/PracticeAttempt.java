package com.muyulu.aijavainterviewer.model.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("practice_attempt")
public class PracticeAttempt {
    @TableId(value="id", type=IdType.AUTO) private Long id;
    private Long userId;
    private Long questionId;
    private String userAnswer;
    private Boolean correct;
    private Integer hitCount;
    private Integer totalPoints;
    private String missedPoints;
    private String analysis;
    private Boolean inMistakeBook;
    private LocalDateTime createdTime;
}

package com.muyulu.aijavainterviewer.model.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("practice_question")
public class PracticeQuestion {
    @TableId(value="id", type=IdType.AUTO) private Long id;
    private Long poolId;
    private Long userId;
    private Integer seq;
    private String content;
    private String category;
    private String level;
    private String keywords;
    private String keyPoints;
    private String suggestedAnswer;
    private LocalDateTime createdTime;
}

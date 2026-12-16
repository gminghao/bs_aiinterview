package com.muyulu.aijavainterviewer.model.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("interview_report")
public class InterviewReport {
    @TableId(value="id", type=IdType.AUTO) private Long id;
    @TableField("chat_id") private Long chatId;
    @TableField("user_id") private Long userId;
    @TableField("overall_score") private Integer overallScore;
    @TableField("summary") private String summary;
    @TableField("strengths") private String strengths;
    @TableField("weaknesses") private String weaknesses;
    @TableField("suggestions") private String suggestions;
    @TableField("resume_score") private Integer resumeScore;
    @TableField("created_time") private LocalDateTime createdTime;
}

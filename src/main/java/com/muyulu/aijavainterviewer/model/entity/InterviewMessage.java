package com.muyulu.aijavainterviewer.model.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("interview_message")
public class InterviewMessage {
    @TableId(value="id", type=IdType.AUTO) private Long id;
    @TableField("chat_id") private Long chatId;
    @TableField("role") private String role;
    @TableField("content") private String content;
    @TableField("created_time") private LocalDateTime createdTime;
}

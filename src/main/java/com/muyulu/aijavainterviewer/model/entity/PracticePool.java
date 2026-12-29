package com.muyulu.aijavainterviewer.model.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("practice_pool")
public class PracticePool {
    @TableId(value="id", type=IdType.AUTO) private Long id;
    private Long userId;
    private String resumeId;
    private Integer questionCount;
    private String categoryStats;
    private LocalDateTime createdTime;
}

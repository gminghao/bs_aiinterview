package com.muyulu.aijavainterviewer.model.vo;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ResumeVo {
    private Long id;
    @TableField("professional_knowledge")
    private String professionalKnowledge;

    @TableField("project_experience")
    private String projectExperience;

    @TableField("internship_experience")
    private String internshipExperience;

    private String originalFilename;

    private String fileType;

    private Long fileSize;

    private String parseStatus;

    private String parseError;

    private Boolean hasFile;

    /** 动态分析：scores/checks/highlights/suggestions/keywords（JSON 透传） */
    private Object analysis;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}

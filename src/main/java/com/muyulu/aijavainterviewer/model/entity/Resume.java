package com.muyulu.aijavainterviewer.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("resumes")
public class Resume {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("resume_id")
    private String resumeId;

    @TableField("professional_knowledge")
    private String professionalKnowledge;

    @TableField("project_experience")
    private String projectExperience;

    @TableField("internship_experience")
    private String internshipExperience;

    @TableField("original_filename")
    private String originalFilename;

    @TableField("file_type")
    private String fileType;

    @TableField("file_size")
    private Long fileSize;

    @TableField("parse_status")
    private String parseStatus;

    @TableField("parse_error")
    private String parseError;

    @TableField("stored_file_name")
    private String storedFileName;

    @TableField("analysis_json")
    private String analysisJson;
    @TableField("markdown_content")
    private String markdownContent;

    @TableField("user_id")
    private Long userId;
    @TableField("title")
    private String title;
    @TableField("is_current")
    private Boolean isCurrent;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}

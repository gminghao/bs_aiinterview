package com.muyulu.aijavainterviewer.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 错题本实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("mistake_book")
public class MistakeBook {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 问题内容
     */
    private String questionContent;
    
    /**
     * 用户的答案
     */
    private String userAnswer;
    
    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
    
    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /** 来源 MANUAL/PRACTICE/INTERVIEW */
    private String source;

    /** 练习题 id（练习纳入时） */
    private Long practiceQuestionId;

    /** 缺失要点 JSON（练习纳入时） */
    private String missedPoints;
}

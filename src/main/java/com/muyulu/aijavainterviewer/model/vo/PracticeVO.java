package com.muyulu.aijavainterviewer.model.vo;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 练习页 VO 集合（不含 keyPoints/suggestedAnswer，防作弊） */
public class PracticeVO {
    @Data public static class LastResult {
        private Long attemptId; private Boolean correct; private Integer hitCount;
        private Integer totalPoints; private Boolean inMistakeBook; private java.util.List<String> missedPoints;
    }
    @Data public static class QuestionItem {
        private Long id; private Integer seq; private String content;
        private String category; private String level; private String keywords;
        private LastResult lastResult;
    }
    @Data public static class Pool {
        private Long poolId; private Integer totalCount;
        private List<QuestionItem> questions;
        private Map<String,Integer> categoryStats;
        private Integer practiced; private Integer correctCount; private Integer wrongCount;
        @JsonFormat(pattern="yyyy-MM-dd HH:mm:ss", timezone="GMT+8")
        private LocalDateTime generatedAt;
    }
    @Data public static class JudgeResult {
        private Long attemptId; private Boolean correct; private Integer hitCount;
        private Integer totalPoints; private List<String> missedPoints;
    }
    @Data public static class Analysis {
        private String analysis; private String suggestedAnswer; private List<String> missedPoints;
    }
    @Data public static class ToMistakeBook {
        private Long mistakeBookId; private Boolean alreadyExists;
    }
}

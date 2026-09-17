package com.onestroke.onestroke.vo;

import lombok.Data;

@Data
public class PracticeRecordVo {
    private Long id;
    private String title;
    private String date;
    private String course;
    private String image;
    private String summary;
    private String teacherComment;
    private String targetChar;
    private String targetStyleId;
    private String referenceId;
    private String courseId;
    private String analysisStatus;
    private java.time.LocalDateTime analysisCompletedAt;
    private Double recentScore;
    private Integer canvasWidth;
    private Integer canvasHeight;
    private String strokesJson;
}

package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class PracticeRecord {
    private Long id;
    private Long userId;
    private String title;
    private String practiceDate;
    private String course;
    private String image;
    private String summary;
    private String teacherComment;
    private String targetChar;
    private String targetStyleId;
    private String referenceId;
    private Integer canvasWidth;
    private Integer canvasHeight;
    private String strokesJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

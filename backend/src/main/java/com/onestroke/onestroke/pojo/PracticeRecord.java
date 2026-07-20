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
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

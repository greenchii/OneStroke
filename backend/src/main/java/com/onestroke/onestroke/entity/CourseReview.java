package com.onestroke.onestroke.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class CourseReview {
    private Long id;
    private Long courseId;
    private String name;
    private Integer star;
    private String content;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

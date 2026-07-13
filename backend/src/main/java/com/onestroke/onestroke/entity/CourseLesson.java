package com.onestroke.onestroke.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class CourseLesson {
    private Long id;
    private Long courseId;
    private String title;
    private Integer duration;
    private String status;
    private String glyph;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

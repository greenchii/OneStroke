package com.onestroke.onestroke.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Course {
    private Long id;
    private String title;
    private String glyph;
    private String style;
    private String age;
    private String level;
    private Integer lessons;
    private Integer learned;
    private String color;
    private String teacher;
    private Integer students;
    private BigDecimal rating;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

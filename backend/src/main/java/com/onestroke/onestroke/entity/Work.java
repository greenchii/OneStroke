package com.onestroke.onestroke.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Work {
    private Long id;
    private Long userId;
    private String title;
    private Integer likes;
    private String image;
    private Boolean deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

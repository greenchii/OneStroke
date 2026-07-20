package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Assignment {
    private Long id;
    private String title;
    private String description;
    private String requirements;
    private String sampleTitle;
    private String sampleImage;
    private String sampleDescription;
    private LocalDateTime dueAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

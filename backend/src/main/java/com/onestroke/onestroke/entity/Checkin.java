package com.onestroke.onestroke.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Checkin {
    private Long id;
    private Long userId;
    private LocalDate checkinDate;
    private String note;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

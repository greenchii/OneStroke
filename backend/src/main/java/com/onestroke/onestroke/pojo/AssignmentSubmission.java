package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class AssignmentSubmission {
    private Long id;
    private Long assignmentId;
    private Long userId;
    private String image;
    private String images;
    private String note;
    private String status;
    private Integer score;
    private String aiLevel;
    private String annotations;
    private String teacherName;
    private String teacherAvatar;
    private String teacherComment;
    private LocalDateTime submittedAt;
    private LocalDateTime correctedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

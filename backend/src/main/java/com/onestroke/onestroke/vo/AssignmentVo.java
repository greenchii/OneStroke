package com.onestroke.onestroke.vo;

import lombok.Data;

@Data
public class AssignmentVo {
    private Long id;
    private String title;
    private String description;
    private String dueAt;
    private String status;
    private String submittedAt;
    private Integer score;
}

package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PracticeRecordRequest {
    @NotBlank
    private String title;

    private String date;
    private String course;
    private String image;
    private String summary;
    private String teacherComment;
}

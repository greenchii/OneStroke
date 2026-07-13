package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class WorkRequest {
    @NotBlank
    private String title;

    private String image;
}

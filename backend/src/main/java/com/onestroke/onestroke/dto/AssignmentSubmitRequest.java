package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.Data;

@Data
public class AssignmentSubmitRequest {
    @NotBlank
    private String image;

    private List<String> images;

    private String note;
}

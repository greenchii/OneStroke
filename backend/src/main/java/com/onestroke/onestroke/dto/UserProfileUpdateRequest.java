package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UserProfileUpdateRequest {
    @NotBlank
    private String name;

    private String grade;
    private String school;
    private String email;
    private Boolean notificationEnabled;
}

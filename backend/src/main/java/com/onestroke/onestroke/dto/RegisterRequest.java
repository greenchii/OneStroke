package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank
    private String account;

    @NotBlank
    private String password;

    private String name;
    private String phone;

    @Pattern(regexp = "student|teacher")
    private String role = "student";
}

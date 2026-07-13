package com.onestroke.onestroke.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class User {
    private Long id;
    private String account;
    private String passwordHash;
    private String name;
    private String phone;
    private String grade;
    private String school;
    private String level;
    private Integer following;
    private Integer followers;
    private Integer works;
    private String avatarText;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

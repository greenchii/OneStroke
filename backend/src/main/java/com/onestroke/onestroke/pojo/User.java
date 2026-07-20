package com.onestroke.onestroke.pojo;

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
    private String role;
    private String email;
    private Boolean notificationEnabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.onestroke.onestroke.vo;

import lombok.Data;

@Data
public class UserVo {
    private Long id;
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
}

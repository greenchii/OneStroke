package com.onestroke.onestroke.vo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class FriendRequestVo {
    private Long id;
    private String message;
    private String status;
    private UserVo user;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

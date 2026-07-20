package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Notification {
    private Long id;
    private Long userId;
    private Long actorUserId;
    private String type;
    private String title;
    private boolean readFlag;
    private String targetType;
    private Long targetId;
    private LocalDateTime createdAt;
}

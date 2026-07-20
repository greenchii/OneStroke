package com.onestroke.onestroke.vo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class NotificationVo {
    private Long id;
    private Long actorUserId;
    private String actorName;
    private String actorAvatarText;
    private String type;
    private String title;
    private boolean read;
    private String targetType;
    private Long targetId;
    private LocalDateTime createdAt;
}

package com.onestroke.onestroke.vo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ConversationVo {
    private Long id;
    private UserVo peerUser;
    private String lastMessage;
    private LocalDateTime lastMessageAt;
    private long unreadCount;
}

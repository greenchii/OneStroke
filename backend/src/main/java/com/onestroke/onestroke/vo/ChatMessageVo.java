package com.onestroke.onestroke.vo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ChatMessageVo {
    private Long id;
    private Long conversationId;
    private Long senderId;
    private String clientMessageId;
    private String type;
    private String content;
    private String image;
    private LocalDateTime sentAt;
    private boolean mine;
}

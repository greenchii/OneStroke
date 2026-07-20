package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ChatMessage {
    private Long id;
    private Long conversationId;
    private Long senderId;
    private String clientMessageId;
    private String type;
    private String content;
    private String image;
    private LocalDateTime sentAt;
}

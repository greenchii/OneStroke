package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ConversationMember {
    private Long conversationId;
    private Long userId;
    private Long lastReadMessageId;
    private LocalDateTime joinedAt;
}

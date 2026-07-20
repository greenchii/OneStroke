package com.onestroke.onestroke.vo;

import java.time.LocalDateTime;

public record ConversationUpdatedVo(
        Long conversationId,
        String lastMessage,
        LocalDateTime lastMessageAt,
        long unreadCount) {
}

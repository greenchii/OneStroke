package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.ChatMessageRequest;
import com.onestroke.onestroke.vo.ChatMessageVo;
import com.onestroke.onestroke.vo.ConversationReadVo;
import com.onestroke.onestroke.vo.ConversationVo;
import java.util.List;

public interface ChatService {
    Long ensureDirectConversation(Long userA, Long userB);
    List<ConversationVo> listConversations(Long userId);
    List<ChatMessageVo> listMessages(Long userId, Long conversationId, Long beforeId, int pageSize);
    ChatMessageVo sendMessage(Long userId, Long conversationId, ChatMessageRequest request);
    ConversationReadVo markRead(Long userId, Long conversationId, Long lastMessageId);
}

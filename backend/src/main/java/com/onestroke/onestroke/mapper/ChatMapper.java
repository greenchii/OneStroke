package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.Conversation;
import com.onestroke.onestroke.pojo.ChatMessage;
import com.onestroke.onestroke.vo.ConversationVo;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface ChatMapper {
    Long findDirectConversationId(@Param("directPairKey") String directPairKey);
    Long findDirectConversationIdForUpdate(@Param("directPairKey") String directPairKey);
    void insertConversation(Conversation conversation);
    void insertMember(@Param("conversationId") Long conversationId, @Param("userId") Long userId);
    long countDirectConversations(@Param("directPairKey") String directPairKey);
    boolean isMember(@Param("conversationId") Long conversationId, @Param("userId") Long userId);
    Conversation findConversationById(@Param("conversationId") Long conversationId);
    List<ConversationVo> listConversations(@Param("userId") Long userId);
    List<ChatMessage> listMessages(@Param("conversationId") Long conversationId,
                                   @Param("beforeId") Long beforeId, @Param("limit") int limit);
    ChatMessage findMessageByClientId(@Param("senderId") Long senderId,
                                      @Param("clientMessageId") String clientMessageId);
    ChatMessage findMessageByClientIdForUpdate(@Param("senderId") Long senderId,
                                               @Param("clientMessageId") String clientMessageId);
    void insertMessage(ChatMessage message);
    void touchConversation(@Param("conversationId") Long conversationId);
    Long findLatestMessageId(@Param("conversationId") Long conversationId);
    void updateLastRead(@Param("conversationId") Long conversationId, @Param("userId") Long userId,
                        @Param("lastMessageId") Long lastMessageId);
    long countUnread(@Param("conversationId") Long conversationId, @Param("userId") Long userId);
    List<Long> listMemberIds(@Param("conversationId") Long conversationId);
}

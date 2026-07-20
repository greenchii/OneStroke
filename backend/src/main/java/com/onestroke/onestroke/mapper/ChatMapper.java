package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.Conversation;
import org.apache.ibatis.annotations.Param;

public interface ChatMapper {
    Long findDirectConversationId(@Param("directPairKey") String directPairKey);
    Long findDirectConversationIdForUpdate(@Param("directPairKey") String directPairKey);
    void insertConversation(Conversation conversation);
    void insertMember(@Param("conversationId") Long conversationId, @Param("userId") Long userId);
    long countDirectConversations(@Param("directPairKey") String directPairKey);
}

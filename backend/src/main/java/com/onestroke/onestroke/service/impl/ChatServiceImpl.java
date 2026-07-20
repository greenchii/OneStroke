package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.mapper.ChatMapper;
import com.onestroke.onestroke.pojo.Conversation;
import com.onestroke.onestroke.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final ChatMapper chatMapper;

    @Override
    @Transactional
    public synchronized Long ensureDirectConversation(Long userA, Long userB) {
        String pairKey = directPairKey(userA, userB);
        Long existingId = chatMapper.findDirectConversationId(pairKey);
        if (existingId != null) {
            return existingId;
        }
        Conversation conversation = new Conversation();
        conversation.setType("direct");
        conversation.setDirectPairKey(pairKey);
        chatMapper.insertConversation(conversation);
        chatMapper.insertMember(conversation.getId(), userA);
        chatMapper.insertMember(conversation.getId(), userB);
        return conversation.getId();
    }

    private String directPairKey(Long a, Long b) {
        return Math.min(a, b) + ":" + Math.max(a, b);
    }
}

package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.dto.ChatMessageRequest;
import com.onestroke.onestroke.mapper.ChatMapper;
import com.onestroke.onestroke.mapper.FriendMapper;
import com.onestroke.onestroke.pojo.ChatMessage;
import com.onestroke.onestroke.pojo.Conversation;
import com.onestroke.onestroke.realtime.RealtimeEvent;
import com.onestroke.onestroke.realtime.RealtimeEventPublisher;
import com.onestroke.onestroke.service.ChatService;
import com.onestroke.onestroke.vo.ChatMessagePageVo;
import com.onestroke.onestroke.vo.ChatMessageVo;
import com.onestroke.onestroke.vo.ConversationReadVo;
import com.onestroke.onestroke.vo.ConversationUpdatedVo;
import com.onestroke.onestroke.vo.ConversationVo;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ChatServiceImpl implements ChatService {

    private final ChatMapper chatMapper;
    private final FriendMapper friendMapper;
    private final RealtimeEventPublisher realtimeEventPublisher;

    @Autowired
    public ChatServiceImpl(ChatMapper chatMapper, FriendMapper friendMapper,
                           RealtimeEventPublisher realtimeEventPublisher) {
        this.chatMapper = chatMapper;
        this.friendMapper = friendMapper;
        this.realtimeEventPublisher = realtimeEventPublisher;
    }

    public ChatServiceImpl(ChatMapper chatMapper) {
        this(chatMapper, null, null);
    }

    @Override
    @Transactional
    public Long ensureDirectConversation(Long userA, Long userB) {
        String pairKey = directPairKey(userA, userB);
        Long existingId = chatMapper.findDirectConversationId(pairKey);
        if (existingId != null) {
            return existingId;
        }
        Conversation conversation = new Conversation();
        conversation.setType("direct");
        conversation.setDirectPairKey(pairKey);
        try {
            chatMapper.insertConversation(conversation);
        } catch (DuplicateKeyException exception) {
            Long competingId = chatMapper.findDirectConversationIdForUpdate(pairKey);
            if (competingId != null) {
                return competingId;
            }
            throw new BusinessException(ErrorCode.CONFLICT, "Direct conversation already exists");
        }
        chatMapper.insertMember(conversation.getId(), userA);
        chatMapper.insertMember(conversation.getId(), userB);
        return conversation.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationVo> listConversations(Long userId) {
        return chatMapper.listConversations(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public ChatMessagePageVo listMessages(Long userId, Long conversationId, Long beforeId, int pageSize) {
        requireMember(conversationId, userId);
        if (pageSize < 1 || pageSize > 100 || (beforeId != null && beforeId < 1)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid message pagination");
        }
        List<ChatMessage> messages = new ArrayList<>(chatMapper.listMessages(conversationId, beforeId, pageSize + 1));
        boolean hasMore = messages.size() > pageSize;
        if (hasMore) {
            messages.remove(messages.size() - 1);
        }
        Long nextBeforeId = hasMore && !messages.isEmpty() ? messages.get(messages.size() - 1).getId() : null;
        Collections.reverse(messages);
        return new ChatMessagePageVo(
                messages.stream().map(message -> toVo(message, userId)).toList(), nextBeforeId, hasMore);
    }

    @Override
    @Transactional
    public ChatMessageVo sendMessage(Long userId, Long conversationId, ChatMessageRequest request) {
        requireMember(conversationId, userId);
        Conversation conversation = chatMapper.findConversationById(conversationId);
        List<Long> memberIds = chatMapper.listMemberIds(conversationId);
        if (conversation == null || !"direct".equals(conversation.getType()) || memberIds.size() != 2) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only direct conversation members can send messages");
        }
        Long peerUserId = memberIds.stream().filter(memberId -> !memberId.equals(userId)).findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN, "Conversation peer not found"));
        if (!friendMapper.areFriends(userId, peerUserId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only current friends can send messages");
        }
        validateMessage(request);

        String clientMessageId = normalizeNullable(request.getClientMessageId());
        ChatMessage message = new ChatMessage();
        message.setConversationId(conversationId);
        message.setSenderId(userId);
        message.setClientMessageId(clientMessageId);
        message.setType(request.getType());
        message.setContent("text".equals(request.getType()) ? request.getContent().trim() : null);
        message.setImage("image".equals(request.getType()) ? request.getImage().trim() : null);
        message.setSentAt(LocalDateTime.now());
        if (clientMessageId != null) {
            ChatMessage existing = chatMapper.findMessageByClientId(userId, clientMessageId);
            if (existing != null) {
                return idempotentResult(existing, message, userId);
            }
        }

        try {
            chatMapper.insertMessage(message);
        } catch (DuplicateKeyException exception) {
            ChatMessage winner = clientMessageId == null
                    ? null
                    : chatMapper.findMessageByClientIdForUpdate(userId, clientMessageId);
            if (winner != null) {
                return idempotentResult(winner, message, userId);
            }
            throw new BusinessException(ErrorCode.CONFLICT, "Message idempotency conflict");
        }
        chatMapper.touchConversation(conversationId);

        ChatMessageVo messageVo = toVo(message, userId);
        for (Long memberId : memberIds) {
            realtimeEventPublisher.publishAfterCommit(List.of(memberId), "chat",
                    RealtimeEvent.of("CHAT_MESSAGE_CREATED", toVo(message, memberId)));
            realtimeEventPublisher.publishAfterCommit(List.of(memberId), "chat",
                    RealtimeEvent.of("CONVERSATION_UPDATED", new ConversationUpdatedVo(
                            conversationId, messagePreview(message), message.getSentAt(),
                            chatMapper.countUnread(conversationId, memberId))));
        }
        return messageVo;
    }

    private ChatMessageVo idempotentResult(ChatMessage existing, ChatMessage requested, Long userId) {
        if (!Objects.equals(existing.getConversationId(), requested.getConversationId())
                || !Objects.equals(existing.getType(), requested.getType())
                || !Objects.equals(existing.getContent(), requested.getContent())
                || !Objects.equals(existing.getImage(), requested.getImage())) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "Client message id already used with different payload");
        }
        return toVo(existing, userId);
    }

    @Override
    @Transactional
    public ConversationReadVo markRead(Long userId, Long conversationId, Long lastMessageId) {
        requireMember(conversationId, userId);
        if (lastMessageId != null && lastMessageId < 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid last message id");
        }
        Long latestMessageId = chatMapper.findLatestMessageId(conversationId);
        Long targetMessageId = lastMessageId == null || latestMessageId == null
                ? latestMessageId
                : Math.min(lastMessageId, latestMessageId);
        chatMapper.updateLastRead(conversationId, userId, targetMessageId);
        return new ConversationReadVo(targetMessageId, chatMapper.countUnread(conversationId, userId));
    }

    private void requireMember(Long conversationId, Long userId) {
        if (!chatMapper.isMember(conversationId, userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Conversation membership required");
        }
    }

    private void validateMessage(ChatMessageRequest request) {
        if ("text".equals(request.getType()) && !StringUtils.hasText(request.getContent())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Text content is required");
        }
        if ("image".equals(request.getType()) && !StringUtils.hasText(request.getImage())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Image URL is required");
        }
        if ("image".equals(request.getType()) && !isHttpUrl(request.getImage().trim())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Image URL must use http or https");
        }
    }

    private boolean isHttpUrl(String value) {
        try {
            URI uri = new URI(value);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && StringUtils.hasText(uri.getHost());
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    private String messagePreview(ChatMessage message) {
        return "image".equals(message.getType()) ? message.getImage() : message.getContent();
    }

    private String normalizeNullable(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private ChatMessageVo toVo(ChatMessage message, Long currentUserId) {
        ChatMessageVo vo = new ChatMessageVo();
        vo.setId(message.getId());
        vo.setConversationId(message.getConversationId());
        vo.setSenderId(message.getSenderId());
        vo.setClientMessageId(message.getClientMessageId());
        vo.setType(message.getType());
        vo.setContent(message.getContent());
        vo.setImage(message.getImage());
        vo.setSentAt(message.getSentAt());
        vo.setMine(currentUserId.equals(message.getSenderId()));
        return vo;
    }

    private String directPairKey(Long a, Long b) {
        return Math.min(a, b) + ":" + Math.max(a, b);
    }
}

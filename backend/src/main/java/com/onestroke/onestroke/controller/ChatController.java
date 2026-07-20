package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.ChatMessageRequest;
import com.onestroke.onestroke.dto.ConversationReadRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.ChatService;
import com.onestroke.onestroke.vo.ChatMessagePageVo;
import com.onestroke.onestroke.vo.ChatMessageVo;
import com.onestroke.onestroke.vo.ConversationReadVo;
import com.onestroke.onestroke.vo.ConversationVo;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/conversations")
    public ApiResponse<List<ConversationVo>> listConversations() {
        return ApiResponse.ok(chatService.listConversations(SecurityUtils.currentUserId()));
    }

    @GetMapping("/conversations/{id}/messages")
    public ApiResponse<ChatMessagePageVo> listMessages(
            @PathVariable Long id,
            @RequestParam(required = false) Long beforeId,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(chatService.listMessages(
                SecurityUtils.currentUserId(), id, beforeId, pageSize));
    }

    @PostMapping("/conversations/{id}/messages")
    public ApiResponse<ChatMessageVo> sendMessage(
            @PathVariable Long id, @Valid @RequestBody ChatMessageRequest request) {
        return ApiResponse.ok(chatService.sendMessage(SecurityUtils.currentUserId(), id, request));
    }

    @PutMapping("/conversations/{id}/read")
    public ApiResponse<ConversationReadVo> markRead(
            @PathVariable Long id, @RequestBody(required = false) ConversationReadRequest request) {
        return ApiResponse.ok(chatService.markRead(SecurityUtils.currentUserId(), id,
                request == null ? null : request.getLastMessageId()));
    }
}

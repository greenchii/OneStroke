package com.onestroke.onestroke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.dto.ChatMessageRequest;
import com.onestroke.onestroke.mapper.ChatMapper;
import com.onestroke.onestroke.mapper.FriendMapper;
import com.onestroke.onestroke.pojo.ChatMessage;
import com.onestroke.onestroke.pojo.Conversation;
import com.onestroke.onestroke.realtime.RealtimeEvent;
import com.onestroke.onestroke.realtime.RealtimeEventPublisher;
import com.onestroke.onestroke.service.impl.ChatServiceImpl;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class ChatIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private RealtimeEventPublisher realtimeEventPublisher;

    @Test
    void membersListConversationsAndPageHistoryWithBeforeIdWithoutLeakingToStrangers() throws Exception {
        RegisteredUser alice = register("student", "Chat Alice");
        RegisteredUser bob = register("teacher", "Chat Bob");
        RegisteredUser stranger = register("student", "Chat Stranger");
        long conversationId = becomeFriends(alice, bob);

        long firstId = sendText(alice, conversationId, "history-1", "first message").path("id").asLong();
        long secondId = sendImage(bob, conversationId, "history-2", "https://cdn.example/two.png")
                .path("id").asLong();
        long thirdId = sendText(alice, conversationId, "history-3", "third message").path("id").asLong();

        mockMvc.perform(get("/api/chat/conversations")
                        .header("Authorization", bearer(bob.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(conversationId))
                .andExpect(jsonPath("$.data[0].peerUser.id").value(alice.id()))
                .andExpect(jsonPath("$.data[0].lastMessage").value("third message"))
                .andExpect(jsonPath("$.data[0].lastMessageAt").isNotEmpty())
                .andExpect(jsonPath("$.data[0].unreadCount").value(2));

        MvcResult latestPage = mockMvc.perform(get("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(bob.token()))
                        .param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].id").value(secondId))
                .andExpect(jsonPath("$.data.items[0].mine").value(true))
                .andExpect(jsonPath("$.data.items[0].image").value("https://cdn.example/two.png"))
                .andExpect(jsonPath("$.data.items[1].id").value(thirdId))
                .andExpect(jsonPath("$.data.items[1].mine").value(false))
                .andExpect(jsonPath("$.data.nextBeforeId").value(secondId))
                .andExpect(jsonPath("$.data.hasMore").value(true))
                .andReturn();
        long beforeId = data(latestPage).path("nextBeforeId").asLong();

        mockMvc.perform(get("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(bob.token()))
                        .param("beforeId", String.valueOf(beforeId))
                        .param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(firstId))
                .andExpect(jsonPath("$.data.nextBeforeId").doesNotExist())
                .andExpect(jsonPath("$.data.hasMore").value(false));

        mockMvc.perform(get("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(stranger.token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/conversations")
                        .header("Authorization", bearer(stranger.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void sendingTextAndImageIsValidatedIdempotentAndPublishesOnlyForNewMessages() throws Exception {
        RegisteredUser alice = register("student", "Sender Alice");
        RegisteredUser bob = register("teacher", "Sender Bob");
        long conversationId = becomeFriends(alice, bob);
        clearInvocations(realtimeEventPublisher);

        JsonNode first = sendText(alice, conversationId, "stable-client-id", "hello");
        JsonNode duplicate = sendText(alice, conversationId, " stable-client-id ", "hello");
        assertThat(duplicate.path("id").asLong()).isEqualTo(first.path("id").asLong());
        assertThat(messageCount(alice.id(), "stable-client-id")).isEqualTo(1);
        assertPerUserChatEvents(alice, bob, conversationId, "hello");

        sendImage(bob, conversationId, "image-client-id", "https://cdn.example/photo.webp");

        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"text\",\"content\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"image\",\"image\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"video\",\"content\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sameClientMessageIdWithDifferentTextReturnsConflictWithoutDuplicateEffects() throws Exception {
        RegisteredUser alice = register("student", "Payload Alice");
        RegisteredUser bob = register("teacher", "Payload Bob");
        long conversationId = becomeFriends(alice, bob);
        clearInvocations(realtimeEventPublisher);

        sendText(alice, conversationId, "payload-conflict", "original");
        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientMessageId":"payload-conflict","type":"text","content":"different"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Client message id already used with different payload"));

        assertThat(messageCount(alice.id(), "payload-conflict")).isEqualTo(1);
        assertPerUserChatEvents(alice, bob, conversationId, "original");
    }

    @Test
    void sameClientMessageIdWithDifferentTypeReturnsConflictWithoutDuplicateEffects() throws Exception {
        RegisteredUser alice = register("student", "Type Alice");
        RegisteredUser bob = register("teacher", "Type Bob");
        long conversationId = becomeFriends(alice, bob);
        clearInvocations(realtimeEventPublisher);

        sendText(alice, conversationId, "type-conflict", "original");
        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientMessageId":"type-conflict","type":"image","image":"https://cdn.example/new.png"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Client message id already used with different payload"));

        assertThat(messageCount(alice.id(), "type-conflict")).isEqualTo(1);
        assertPerUserChatEvents(alice, bob, conversationId, "original");
    }

    @Test
    void concurrentSameSenderClientMessageIdReturnsOneWinnerWithoutDuplicateEffects() throws Exception {
        RegisteredUser alice = register("student", "Concurrent Alice");
        RegisteredUser bob = register("teacher", "Concurrent Bob");
        long conversationId = becomeFriends(alice, bob);
        clearInvocations(realtimeEventPublisher);
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<MvcResult> first = executor.submit(() -> sendConcurrent(
                    alice, conversationId, "concurrent-id", start));
            Future<MvcResult> second = executor.submit(() -> sendConcurrent(
                    alice, conversationId, " concurrent-id ", start));
            MvcResult firstResult = first.get();
            MvcResult secondResult = second.get();

            assertThat(firstResult.getResponse().getStatus()).isEqualTo(200);
            assertThat(secondResult.getResponse().getStatus()).isEqualTo(200);
            assertThat(data(firstResult).path("id").asLong()).isEqualTo(data(secondResult).path("id").asLong());
            assertThat(messageCount(alice.id(), "concurrent-id")).isEqualTo(1);
            assertPerUserChatEvents(alice, bob, conversationId, "concurrent hello");
        } finally {
            executor.shutdownNow();
        }
    }

    @ParameterizedTest(name = "{0} concurrent duplicate requests persist one message")
    @ValueSource(ints = {2, 5, 10, 20})
    void concurrentDuplicateRequestMatrixPersistsOneMessage(int concurrency) throws Exception {
        RegisteredUser alice = register("student", "Load Alice " + concurrency);
        RegisteredUser bob = register("teacher", "Load Bob " + concurrency);
        long conversationId = becomeFriends(alice, bob);
        clearInvocations(realtimeEventPublisher);
        String clientMessageId = "concurrent-load-" + concurrency;
        CyclicBarrier start = new CyclicBarrier(concurrency);
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        try {
            List<Future<MvcResult>> futures = new ArrayList<>();
            for (int index = 0; index < concurrency; index++) {
                futures.add(executor.submit(() -> sendConcurrent(
                        alice, conversationId, clientMessageId, start)));
            }

            List<Integer> statuses = new ArrayList<>();
            for (Future<MvcResult> future : futures) {
                statuses.add(future.get().getResponse().getStatus());
            }
            long successCount = statuses.stream().filter(status -> status == 200).count();
            long conflictCount = statuses.stream().filter(status -> status == 409).count();
            long persistedCount = messageCount(alice.id(), clientMessageId);

            System.out.printf(
                    "CHAT_IDEMPOTENCY concurrency=%d success=%d conflict=%d persisted=%d%n",
                    concurrency, successCount, conflictCount, persistedCount);
            assertThat(statuses).allMatch(status -> status == 200 || status == 409);
            assertThat(successCount + conflictCount).isEqualTo(concurrency);
            assertThat(successCount).isGreaterThanOrEqualTo(1);
            assertThat(persistedCount).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void duplicateKeyWithoutVisibleWinnerReturnsStableConflictWithoutMutationOrSqlLeak() {
        ChatMapper chatMapper = mock(ChatMapper.class);
        FriendMapper friendMapper = mock(FriendMapper.class);
        RealtimeEventPublisher publisher = mock(RealtimeEventPublisher.class);
        Conversation conversation = new Conversation();
        conversation.setId(9L);
        conversation.setType("direct");
        when(chatMapper.isMember(9L, 1L)).thenReturn(true);
        when(chatMapper.findConversationById(9L)).thenReturn(conversation);
        when(chatMapper.listMemberIds(9L)).thenReturn(List.of(1L, 2L));
        when(friendMapper.areFriends(1L, 2L)).thenReturn(true);
        when(chatMapper.findMessageByClientId(1L, "missing-winner")).thenReturn(null);
        doThrow(new org.springframework.dao.DuplicateKeyException("insert into chat_messages secret sql"))
                .when(chatMapper).insertMessage(any());
        ChatMessageRequest request = new ChatMessageRequest();
        request.setClientMessageId("missing-winner");
        request.setType("text");
        request.setContent("hello");

        assertThatThrownBy(() -> new ChatServiceImpl(chatMapper, friendMapper, publisher)
                .sendMessage(1L, 9L, request))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT))
                .hasMessage("Message idempotency conflict")
                .hasMessageNotContaining("insert into");
        assertThat(org.mockito.Mockito.mockingDetails(chatMapper).getInvocations().stream()
                .map(invocation -> invocation.getMethod().getName())
                .filter(methodName -> methodName.startsWith("findMessageByClientId"))
                .toList())
                .containsExactly("findMessageByClientId", "findMessageByClientIdForUpdate");
        verify(chatMapper, never()).touchConversation(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void concurrentWinnerWithDifferentPayloadReturnsConflictWithoutMutationOrEvent() {
        ChatMapper chatMapper = mock(ChatMapper.class);
        FriendMapper friendMapper = mock(FriendMapper.class);
        RealtimeEventPublisher publisher = mock(RealtimeEventPublisher.class);
        Conversation conversation = new Conversation();
        conversation.setId(9L);
        conversation.setType("direct");
        ChatMessage winner = new ChatMessage();
        winner.setId(22L);
        winner.setConversationId(9L);
        winner.setSenderId(1L);
        winner.setClientMessageId("racing-payload");
        winner.setType("text");
        winner.setContent("original");
        when(chatMapper.isMember(9L, 1L)).thenReturn(true);
        when(chatMapper.findConversationById(9L)).thenReturn(conversation);
        when(chatMapper.listMemberIds(9L)).thenReturn(List.of(1L, 2L));
        when(friendMapper.areFriends(1L, 2L)).thenReturn(true);
        when(chatMapper.findMessageByClientId(1L, "racing-payload")).thenReturn(null);
        doThrow(new org.springframework.dao.DuplicateKeyException("duplicate"))
                .when(chatMapper).insertMessage(any());
        when(chatMapper.findMessageByClientIdForUpdate(1L, "racing-payload")).thenReturn(winner);
        ChatMessageRequest request = new ChatMessageRequest();
        request.setClientMessageId("racing-payload");
        request.setType("text");
        request.setContent("different");

        assertThatThrownBy(() -> new ChatServiceImpl(chatMapper, friendMapper, publisher)
                .sendMessage(1L, 9L, request))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT))
                .hasMessage("Client message id already used with different payload");
        verify(chatMapper, never()).touchConversation(any());
        verifyNoInteractions(publisher);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "file:///tmp/photo.png",
            "javascript:alert(1)",
            "data:image/png;base64,AAAA",
            "ftp://cdn.example/photo.png",
            "https:///missing-host.png"
    })
    void imageMessagesRejectNonHttpUrls(String invalidImage) throws Exception {
        RegisteredUser alice = register("student", "Image Alice");
        RegisteredUser bob = register("teacher", "Image Bob");
        long conversationId = becomeFriends(alice, bob);

        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "type", "image", "image", invalidImage))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyCurrentFriendsWhoAreMembersCanSend() throws Exception {
        RegisteredUser alice = register("student", "Former Alice");
        RegisteredUser bob = register("teacher", "Former Bob");
        RegisteredUser stranger = register("student", "Nonmember");
        long conversationId = becomeFriends(alice, bob);

        jdbcTemplate.update("delete from friendships where user_id in (?, ?) and friend_user_id in (?, ?)",
                alice.id(), bob.id(), alice.id(), bob.id());

        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"text\",\"content\":\"not friends\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(stranger.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"text\",\"content\":\"not a member\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void markingReadClearsOnlyCurrentMembersUnreadAndStoresLatestMessage() throws Exception {
        RegisteredUser alice = register("student", "Read Alice");
        RegisteredUser bob = register("teacher", "Read Bob");
        long conversationId = becomeFriends(alice, bob);
        long messageId = sendText(alice, conversationId, "read-message", "please read").path("id").asLong();

        mockMvc.perform(put("/api/chat/conversations/{id}/read", conversationId)
                        .header("Authorization", bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastReadMessageId").value(messageId))
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        assertThat(lastReadMessageId(conversationId, bob.id())).isEqualTo(messageId);
        assertThat(lastReadMessageId(conversationId, alice.id())).isNull();
        mockMvc.perform(get("/api/chat/conversations")
                        .header("Authorization", bearer(bob.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].unreadCount").value(0));
    }

    private RegisteredUser register(String role, String name) throws Exception {
        String account = role + "-" + UUID.randomUUID();
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456","name":"%s","role":"%s"}
                                """.formatted(account, name, role)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode responseData = data(result);
        return new RegisteredUser(responseData.path("user").path("id").asLong(), responseData.path("token").asText());
    }

    private long becomeFriends(RegisteredUser requester, RegisteredUser recipient) throws Exception {
        MvcResult request = mockMvc.perform(post("/api/friend-requests")
                        .header("Authorization", bearer(requester.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetUserId\":" + recipient.id() + "}"))
                .andExpect(status().isOk())
                .andReturn();
        MvcResult accepted = mockMvc.perform(put("/api/friend-requests/{id}/accept", data(request).path("id").asLong())
                        .header("Authorization", bearer(recipient.token())))
                .andExpect(status().isOk())
                .andReturn();
        return data(accepted).path("conversationId").asLong();
    }

    private JsonNode sendText(RegisteredUser sender, long conversationId, String clientId, String content)
            throws Exception {
        return send(sender, conversationId, """
                {"clientMessageId":"%s","type":"text","content":"%s"}
                """.formatted(clientId, content));
    }

    private JsonNode sendImage(RegisteredUser sender, long conversationId, String clientId, String image)
            throws Exception {
        return send(sender, conversationId, """
                {"clientMessageId":"%s","type":"image","image":"%s"}
                """.formatted(clientId, image));
    }

    private JsonNode send(RegisteredUser sender, long conversationId, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(sender.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.senderId").value(sender.id()))
                .andExpect(jsonPath("$.data.sentAt").isNotEmpty())
                .andExpect(jsonPath("$.data.mine").value(true))
                .andReturn();
        return data(result);
    }

    private MvcResult sendConcurrent(RegisteredUser sender, long conversationId,
                                     String clientMessageId, CyclicBarrier start) throws Exception {
        start.await();
        return mockMvc.perform(post("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(sender.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientMessageId":"%s","type":"text","content":"concurrent hello"}
                                """.formatted(clientMessageId)))
                .andReturn();
    }

    @SuppressWarnings("unchecked")
    private void assertPerUserChatEvents(RegisteredUser sender, RegisteredUser receiver,
                                         long conversationId, String lastMessage) {
        ArgumentCaptor<Collection<Long>> recipients = ArgumentCaptor.forClass(Collection.class);
        ArgumentCaptor<RealtimeEvent> events = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtimeEventPublisher, times(4)).publishAfterCommit(recipients.capture(),
                org.mockito.ArgumentMatchers.eq("chat"), events.capture());
        assertThat(recipients.getAllValues().stream().flatMap(Collection::stream).toList())
                .containsExactlyInAnyOrder(sender.id(), sender.id(), receiver.id(), receiver.id());

        int messageEvents = 0;
        int conversationEvents = 0;
        for (int index = 0; index < events.getAllValues().size(); index++) {
            Collection<Long> recipient = recipients.getAllValues().get(index);
            assertThat(recipient).hasSize(1);
            long recipientId = recipient.iterator().next();
            JsonNode payload = objectMapper.valueToTree(events.getAllValues().get(index).payload());
            if ("CHAT_MESSAGE_CREATED".equals(events.getAllValues().get(index).type())) {
                messageEvents++;
                assertThat(payload.path("mine").asBoolean()).isEqualTo(recipientId == sender.id());
            } else if ("CONVERSATION_UPDATED".equals(events.getAllValues().get(index).type())) {
                conversationEvents++;
                assertThat(payload.path("conversationId").asLong()).isEqualTo(conversationId);
                assertThat(payload.path("lastMessage").asText()).isEqualTo(lastMessage);
                assertThat(payload.path("lastMessageAt").isTextual()).isTrue();
                assertThat(payload.path("unreadCount").asLong()).isEqualTo(recipientId == sender.id() ? 0 : 1);
            }
        }
        assertThat(messageEvents).isEqualTo(2);
        assertThat(conversationEvents).isEqualTo(2);
    }

    private long messageCount(long senderId, String clientMessageId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from chat_messages where sender_id = ? and client_message_id = ?",
                Long.class, senderId, clientMessageId);
    }

    private Long lastReadMessageId(long conversationId, long userId) {
        return jdbcTemplate.queryForObject("""
                select last_read_message_id from conversation_members
                where conversation_id = ? and user_id = ?
                """, Long.class, conversationId, userId);
    }

    private JsonNode data(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record RegisteredUser(long id, String token) {
    }
}

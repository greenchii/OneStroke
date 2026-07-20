package com.onestroke.onestroke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.realtime.RealtimeEventPublisher;
import java.util.Collection;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(secondId))
                .andExpect(jsonPath("$.data[0].mine").value(true))
                .andExpect(jsonPath("$.data[0].image").value("https://cdn.example/two.png"))
                .andExpect(jsonPath("$.data[1].id").value(thirdId))
                .andExpect(jsonPath("$.data[1].mine").value(false))
                .andReturn();
        long beforeId = data(latestPage).path(0).path("id").asLong();

        mockMvc.perform(get("/api/chat/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(bob.token()))
                        .param("beforeId", String.valueOf(beforeId))
                        .param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(firstId));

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
        verify(realtimeEventPublisher, times(2)).publishAfterCommit(
                eq((Collection<Long>) java.util.List.of(alice.id(), bob.id())), eq("chat"), any());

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

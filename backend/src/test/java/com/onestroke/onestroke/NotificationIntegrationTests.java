package com.onestroke.onestroke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class NotificationIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void listsAllAndFriendNotificationsWithStableCountsAndPagination() throws Exception {
        RegisteredUser user = register("student", "Notification Owner");
        RegisteredUser actor = register("teacher", "Notification Actor");
        insertNotification(user.id(), actor.id(), "friend", "Friend request one", false);
        insertNotification(user.id(), actor.id(), "like", "Like received", false);
        insertNotification(user.id(), actor.id(), "friend", "Friend request two", true);

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(user.token()))
                        .param("type", "all")
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(2))
                .andExpect(jsonPath("$.data.categoryCounts.all").value(3))
                .andExpect(jsonPath("$.data.categoryCounts.like").value(1))
                .andExpect(jsonPath("$.data.categoryCounts.comment").value(0))
                .andExpect(jsonPath("$.data.categoryCounts.follow").value(0))
                .andExpect(jsonPath("$.data.categoryCounts.system").value(0))
                .andExpect(jsonPath("$.data.categoryCounts.friend").value(2))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].read").isBoolean());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(user.token()))
                        .param("type", "friend")
                        .param("page", "2")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].type").value("friend"));
    }

    @Test
    void marksOwnedNotificationAndAllUnreadWhileRejectingUnauthorizedMutation() throws Exception {
        RegisteredUser owner = register("student", "Read Owner");
        RegisteredUser stranger = register("teacher", "Read Stranger");
        long firstId = insertNotification(owner.id(), stranger.id(), "friend", "First", false);
        insertNotification(owner.id(), stranger.id(), "system", "Second", false);
        long foreignId = insertNotification(stranger.id(), owner.id(), "like", "Foreign", false);

        mockMvc.perform(put("/api/notifications/{id}/read", foreignId)
                        .header("Authorization", bearer(owner.token())))
                .andExpect(status().isNotFound());
        assertThat(readFlag(foreignId)).isFalse();

        mockMvc.perform(put("/api/notifications/{id}/read", firstId)
                        .header("Authorization", bearer(owner.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(1));
        assertThat(readFlag(firstId)).isTrue();

        mockMvc.perform(put("/api/notifications/read-all")
                        .header("Authorization", bearer(owner.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(1));
        assertThat(unreadCount(owner.id())).isZero();
        assertThat(readFlag(foreignId)).isFalse();
    }

    @Test
    void creatingFriendRequestPersistsFriendNotificationForRecipient() throws Exception {
        RegisteredUser requester = register("student", "Alice Requester");
        RegisteredUser recipient = register("teacher", "Bob Recipient");

        MvcResult result = mockMvc.perform(post("/api/friend-requests")
                        .header("Authorization", bearer(requester.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetUserId\":" + recipient.id() + "}"))
                .andExpect(status().isOk())
                .andReturn();
        long requestId = data(result).path("id").asLong();

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(recipient.token()))
                        .param("type", "friend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].actorUserId").value(requester.id()))
                .andExpect(jsonPath("$.data.items[0].title").value("Alice Requester 请求添加你为好友"))
                .andExpect(jsonPath("$.data.items[0].targetType").value("friend_request"))
                .andExpect(jsonPath("$.data.items[0].targetId").value(requestId));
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

    private long insertNotification(long userId, long actorUserId, String type, String title, boolean read) {
        jdbcTemplate.update("""
                insert into notifications (user_id, actor_user_id, type, title, read_flag, target_type, target_id)
                values (?, ?, ?, ?, ?, 'test_target', 99)
                """, userId, actorUserId, type, title, read);
        return jdbcTemplate.queryForObject("select max(id) from notifications where user_id = ?", Long.class, userId);
    }

    private boolean readFlag(long id) {
        return jdbcTemplate.queryForObject("select read_flag from notifications where id = ?", Boolean.class, id);
    }

    private long unreadCount(long userId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from notifications where user_id = ? and read_flag = false", Long.class, userId);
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

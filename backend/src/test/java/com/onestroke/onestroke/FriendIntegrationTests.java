package com.onestroke.onestroke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.mapper.ChatMapper;
import com.onestroke.onestroke.mapper.FriendMapper;
import com.onestroke.onestroke.mapper.UserMapper;
import com.onestroke.onestroke.pojo.FriendRequest;
import com.onestroke.onestroke.pojo.User;
import com.onestroke.onestroke.realtime.RealtimeEventPublisher;
import com.onestroke.onestroke.service.ChatService;
import com.onestroke.onestroke.service.NotificationService;
import com.onestroke.onestroke.service.impl.FriendServiceImpl;
import com.onestroke.onestroke.service.impl.ChatServiceImpl;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.mockito.InOrder;
import org.springframework.dao.DuplicateKeyException;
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
class FriendIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void friendRequestLifecycleCreatesOneDirectConversationAndSupportsRemoval() throws Exception {
        RegisteredUser student = register("student", "李同学");
        RegisteredUser teacher = register("teacher", "王集成老师");

        mockMvc.perform(get("/api/users/search")
                        .header("Authorization", bearer(student.token()))
                        .param("keyword", "王集成")
                        .param("role", "teacher"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(teacher.id()))
                .andExpect(jsonPath("$.data.items[0].role").value("teacher"))
                .andExpect(jsonPath("$.data.total").value(1));

        MvcResult created = mockMvc.perform(post("/api/friend-requests")
                        .header("Authorization", bearer(student.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetUserId":%d,"message":"想向您请教书法"}
                                """.formatted(teacher.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andReturn();
        long requestId = data(created).path("id").asLong();

        mockMvc.perform(get("/api/friend-requests")
                        .header("Authorization", bearer(teacher.token()))
                        .param("type", "received")
                        .param("status", "pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(requestId))
                .andExpect(jsonPath("$.data.items[0].user.id").value(student.id()))
                .andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(put("/api/friend-requests/{id}/accept", requestId)
                        .header("Authorization", bearer(teacher.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("accepted"))
                .andExpect(jsonPath("$.data.friend.id").value(student.id()))
                .andExpect(jsonPath("$.data.conversationId").isNumber());

        mockMvc.perform(get("/api/friends").header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(teacher.id()));
        mockMvc.perform(get("/api/friends").header("Authorization", bearer(teacher.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(student.id()));

        assertThat(directConversationCount(student.id(), teacher.id())).isEqualTo(1);

        mockMvc.perform(delete("/api/friends/{friendUserId}", teacher.id())
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.removed").value(true))
                .andExpect(jsonPath("$.data.friendUserId").value(teacher.id()));
        mockMvc.perform(get("/api/friends").header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
        mockMvc.perform(get("/api/friends").header("Authorization", bearer(teacher.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void requestValidationAndAuthorizationReturnExactStatusesWithoutDuplicateConversation() throws Exception {
        RegisteredUser requester = register("student", "申请人");
        RegisteredUser recipient = register("teacher", "接收人");
        RegisteredUser stranger = register("student", "旁观者");

        mockMvc.perform(post("/api/friend-requests")
                        .header("Authorization", bearer(requester.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetUserId\":" + requester.id() + "}"))
                .andExpect(status().isBadRequest());

        long requestId = createRequest(requester, recipient.id());
        mockMvc.perform(post("/api/friend-requests")
                        .header("Authorization", bearer(requester.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetUserId\":" + recipient.id() + "}"))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/friend-requests/{id}/accept", requestId)
                        .header("Authorization", bearer(stranger.token())))
                .andExpect(status().isForbidden());
        assertThat(directConversationCount(requester.id(), recipient.id())).isZero();

        mockMvc.perform(put("/api/friend-requests/{id}/accept", requestId)
                        .header("Authorization", bearer(recipient.token())))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/friend-requests/{id}/accept", requestId)
                        .header("Authorization", bearer(recipient.token())))
                .andExpect(status().isConflict());
        assertThat(directConversationCount(requester.id(), recipient.id())).isEqualTo(1);
    }

    @Test
    void recipientCanRejectPendingRequestAndItCannotBeProcessedAgain() throws Exception {
        RegisteredUser requester = register("student", "拒绝申请人");
        RegisteredUser recipient = register("teacher", "拒绝接收人");
        long requestId = createRequest(requester, recipient.id());

        mockMvc.perform(put("/api/friend-requests/{id}/reject", requestId)
                        .header("Authorization", bearer(recipient.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("rejected"));
        mockMvc.perform(put("/api/friend-requests/{id}/reject", requestId)
                        .header("Authorization", bearer(recipient.token())))
                .andExpect(status().isConflict());
    }

    @Test
    void createRequestLocksUsersInStableOrderBeforeCheckingForConflicts() {
        FriendMapper friendMapper = mock(FriendMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        User target = new User();
        target.setId(2L);
        User requester = new User();
        requester.setId(9L);
        requester.setName("Requester");
        target.setName("目标用户");
        when(userMapper.findById(2L)).thenReturn(target);
        when(userMapper.findById(9L)).thenReturn(requester);
        when(friendMapper.lockUsersForUpdate(2L, 9L)).thenReturn(List.of(2L, 9L));
        doAnswer(invocation -> {
            invocation.<FriendRequest>getArgument(0).setId(88L);
            return 1;
        }).when(friendMapper).insertRequest(any(FriendRequest.class));
        FriendServiceImpl service = new FriendServiceImpl(friendMapper, userMapper,
                mock(ChatService.class), mock(NotificationService.class), mock(RealtimeEventPublisher.class));

        com.onestroke.onestroke.dto.FriendRequestCreateRequest request =
                new com.onestroke.onestroke.dto.FriendRequestCreateRequest();
        request.setTargetUserId(2L);
        service.createRequest(9L, request);

        InOrder databaseOrder = inOrder(friendMapper, userMapper);
        databaseOrder.verify(friendMapper).lockUsersForUpdate(2L, 9L);
        databaseOrder.verify(userMapper).findById(2L);
        List<org.mockito.invocation.Invocation> calls = new ArrayList<>(mockingDetails(friendMapper).getInvocations());
        assertThat(calls.get(0).getMethod().getName()).isEqualTo("lockUsersForUpdate");
        assertThat(calls.get(0).getArguments()).containsExactly(2L, 9L);
    }

    @Test
    void acceptLocksUsersInStableOrderBeforeStatusTransition() {
        FriendMapper friendMapper = mock(FriendMapper.class);
        FriendRequest pending = new FriendRequest();
        pending.setId(77L);
        pending.setRequesterId(9L);
        pending.setRecipientId(2L);
        pending.setStatus("pending");
        when(friendMapper.findRequestById(77L)).thenReturn(pending);
        when(friendMapper.findRequestByIdForUpdate(77L)).thenReturn(pending);
        User requester = new User();
        requester.setId(9L);
        UserMapper userMapper = mock(UserMapper.class);
        when(userMapper.findById(9L)).thenReturn(requester);
        when(friendMapper.transitionRequest(77L, 2L, "pending", "accepted")).thenReturn(1);
        ChatService chatService = mock(ChatService.class);
        when(chatService.ensureDirectConversation(9L, 2L)).thenReturn(100L);
        FriendServiceImpl service = new FriendServiceImpl(friendMapper, userMapper,
                chatService, mock(NotificationService.class), mock(RealtimeEventPublisher.class));

        service.accept(2L, 77L);

        List<org.mockito.invocation.Invocation> calls = new ArrayList<>(mockingDetails(friendMapper).getInvocations());
        assertThat(calls.get(0).getMethod().getName()).isEqualTo("findRequestByIdForUpdate");
        assertThat(calls.get(1).getMethod().getName()).isEqualTo("lockUsersForUpdate");
        assertThat(calls.get(1).getArguments()).containsExactly(2L, 9L);
        assertThat(calls.get(2).getMethod().getName()).isEqualTo("findRequestById");
        assertThat(calls.get(3).getMethod().getName()).isEqualTo("transitionRequest");
    }

    @Test
    void concurrentOppositeRequestsProduceOnePendingAndOneConflict() throws Exception {
        RegisteredUser first = register("student", "并发甲");
        RegisteredUser second = register("teacher", "并发乙");
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> firstStatus = executor.submit(() -> createRequestStatus(first, second.id(), start));
            Future<Integer> secondStatus = executor.submit(() -> createRequestStatus(second, first.id(), start));
            List<Integer> statuses = new ArrayList<>(List.of(firstStatus.get(), secondStatus.get()));
            Collections.sort(statuses);
            assertThat(statuses).containsExactly(200, 409);
            assertThat(pendingRequestCount(first.id(), second.id())).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentSameDirectionRequestsProduceOnePendingAndOneConflict() throws Exception {
        RegisteredUser requester = register("student", "同向并发甲");
        RegisteredUser recipient = register("teacher", "同向并发乙");
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> firstStatus = executor.submit(() -> createRequestStatus(requester, recipient.id(), start));
            Future<Integer> secondStatus = executor.submit(() -> createRequestStatus(requester, recipient.id(), start));
            List<Integer> statuses = new ArrayList<>(List.of(firstStatus.get(), secondStatus.get()));
            Collections.sort(statuses);
            assertThat(statuses).containsExactly(200, 409);
            assertThat(pendingRequestCount(requester.id(), recipient.id())).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void directConversationUniqueConflictReturnsConversationCreatedByCompetitor() {
        ChatMapper chatMapper = mock(ChatMapper.class);
        when(chatMapper.findDirectConversationId("2:9")).thenReturn(null);
        when(chatMapper.findDirectConversationIdForUpdate("2:9")).thenReturn(42L);
        doAnswer(invocation -> {
            throw new DuplicateKeyException("duplicate direct_pair_key");
        }).when(chatMapper).insertConversation(any());

        Long conversationId = new ChatServiceImpl(chatMapper).ensureDirectConversation(9L, 2L);

        assertThat(conversationId).isEqualTo(42L);
        assertThat(mockingDetails(chatMapper).getInvocations().stream()
                .map(invocation -> invocation.getMethod().getName()).toList())
                .containsExactly("findDirectConversationId", "insertConversation",
                        "findDirectConversationIdForUpdate");
    }

    @Test
    void directConversationUniqueConflictWithoutWinnerReturnsStableConflict() {
        ChatMapper chatMapper = mock(ChatMapper.class);
        when(chatMapper.findDirectConversationId("2:9")).thenReturn(null);
        when(chatMapper.findDirectConversationIdForUpdate("2:9")).thenReturn(null);
        doAnswer(invocation -> {
            throw new DuplicateKeyException("duplicate direct_pair_key");
        }).when(chatMapper).insertConversation(any());

        assertThatThrownBy(() -> new ChatServiceImpl(chatMapper).ensureDirectConversation(9L, 2L))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT))
                .hasMessage("Direct conversation already exists");
    }

    @Test
    void concurrentAcceptProducesOneSuccessOneConflictAndOneConversation() throws Exception {
        RegisteredUser requester = register("student", "并发申请人");
        RegisteredUser recipient = register("teacher", "并发接收人");
        long requestId = createRequest(requester, recipient.id());
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> firstStatus = executor.submit(() -> acceptStatus(recipient, requestId, start));
            Future<Integer> secondStatus = executor.submit(() -> acceptStatus(recipient, requestId, start));
            List<Integer> statuses = new ArrayList<>(List.of(firstStatus.get(), secondStatus.get()));
            Collections.sort(statuses);
            assertThat(statuses).containsExactly(200, 409);
            assertThat(directConversationCount(requester.id(), recipient.id())).isEqualTo(1);
            assertThat(friendshipCount(requester.id(), recipient.id())).isEqualTo(2);
        } finally {
            executor.shutdownNow();
        }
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

    private long createRequest(RegisteredUser requester, long recipientId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/friend-requests")
                        .header("Authorization", bearer(requester.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetUserId\":" + recipientId + "}"))
                .andExpect(status().isOk())
                .andReturn();
        return data(result).path("id").asLong();
    }

    private int createRequestStatus(RegisteredUser requester, long recipientId, CyclicBarrier start) throws Exception {
        start.await();
        return mockMvc.perform(post("/api/friend-requests")
                        .header("Authorization", bearer(requester.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetUserId\":" + recipientId + "}"))
                .andReturn().getResponse().getStatus();
    }

    private int acceptStatus(RegisteredUser recipient, long requestId, CyclicBarrier start) throws Exception {
        start.await();
        return mockMvc.perform(put("/api/friend-requests/{id}/accept", requestId)
                        .header("Authorization", bearer(recipient.token())))
                .andReturn().getResponse().getStatus();
    }

    private JsonNode data(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private long directConversationCount(long userA, long userB) {
        String pairKey = Math.min(userA, userB) + ":" + Math.max(userA, userB);
        return jdbcTemplate.queryForObject(
                "select count(*) from conversations where direct_pair_key = ?", Long.class, pairKey);
    }

    private long pendingRequestCount(long userA, long userB) {
        return jdbcTemplate.queryForObject("""
                select count(*) from friend_requests
                where status = 'pending'
                  and ((requester_id = ? and recipient_id = ?) or (requester_id = ? and recipient_id = ?))
                """, Long.class, userA, userB, userB, userA);
    }

    private long friendshipCount(long userA, long userB) {
        return jdbcTemplate.queryForObject("""
                select count(*) from friendships
                where (user_id = ? and friend_user_id = ?) or (user_id = ? and friend_user_id = ?)
                """, Long.class, userA, userB, userB, userA);
    }

    private record RegisteredUser(long id, String token) {
    }
}

package com.onestroke.onestroke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.realtime.RealtimeEvent;
import com.onestroke.onestroke.realtime.StompRealtimeEventPublisher;
import com.onestroke.onestroke.security.JwtProperties;
import com.onestroke.onestroke.security.JwtService;
import com.onestroke.onestroke.security.WebSocketAuthInterceptor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.support.TransactionTemplate;

class WebSocketIntegrationTests {

    private static final String TEST_SECRET = "websocket-test-secret-key-at-least-32-bytes";

    private final JwtService jwtService = new JwtService(new JwtProperties(TEST_SECRET, 60));
    private final WebSocketAuthInterceptor interceptor = new WebSocketAuthInterceptor(jwtService);
    private final MessageChannel channel = mock(MessageChannel.class);

    @Test
    void connectWithValidBearerTokenSetsUserIdPrincipal() {
        Long userId = 42L;
        String token = jwtService.generateToken(userId, "learner");

        Message<?> authenticated = interceptor.preSend(connectMessage("Bearer " + token), channel);

        assertThat(SimpMessageHeaderAccessor.wrap(authenticated).getUser())
                .isNotNull()
                .extracting(principal -> principal.getName())
                .isEqualTo(userId.toString());
    }

    @Test
    void connectWithInvalidOrMissingBearerTokenIsDenied() {
        assertThatThrownBy(() -> interceptor.preSend(connectMessage("Bearer invalid"), channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Invalid WebSocket token");
        assertThatThrownBy(() -> interceptor.preSend(connectMessage(null), channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Invalid WebSocket token");
    }

    @Test
    void realtimeEventIsNotSentBeforeCommitAndIsSentToEveryUserAfterCommit() {
        SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
        StompRealtimeEventPublisher publisher = new StompRealtimeEventPublisher(messagingTemplate);
        TransactionTemplate transactions = transactionTemplate();
        RealtimeEvent event = RealtimeEvent.of("chat.message.created", Map.of("messageId", 9L));

        transactions.executeWithoutResult(status -> {
            publisher.publishAfterCommit(List.of(42L, 84L), "chat", event);
            verifyNoInteractions(messagingTemplate);
        });

        verify(messagingTemplate).convertAndSendToUser("42", "/queue/chat", event);
        verify(messagingTemplate).convertAndSendToUser("84", "/queue/chat", event);
    }

    @Test
    void realtimeEventIsSentImmediatelyWithoutTransaction() {
        SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
        StompRealtimeEventPublisher publisher = new StompRealtimeEventPublisher(messagingTemplate);
        RealtimeEvent event = RealtimeEvent.of("friend.request.created", Map.of("requestId", 3L));

        publisher.publishAfterCommit(List.of(42L), "friends", event);

        verify(messagingTemplate).convertAndSendToUser("42", "/queue/friends", event);
    }

    @Test
    void realtimeEventSerializesWithStableWireFieldNames() throws Exception {
        RealtimeEvent event = RealtimeEvent.of("chat.message.created", Map.of("messageId", 9L));
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsBytes(event));

        assertThat(json.properties()).extracting(Map.Entry::getKey)
                .containsExactlyInAnyOrderElementsOf(Set.of("type", "payload", "timestamp"));
        assertThat(json.path("type").asText()).isEqualTo("chat.message.created");
        assertThat(json.path("payload").path("messageId").asLong()).isEqualTo(9L);
        assertThat(json.path("timestamp").isTextual()).isTrue();
    }

    @Test
    void unsupportedQueueIsRejected() {
        SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
        StompRealtimeEventPublisher publisher = new StompRealtimeEventPublisher(messagingTemplate);
        RealtimeEvent event = RealtimeEvent.of("unknown", Map.of());

        assertThatThrownBy(() -> publisher.publishAfterCommit(List.of(42L), "admin", event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unsupported realtime queue: admin");
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    void transactionUsesRecipientSnapshotTakenWhenPublishIsRequested() {
        SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
        StompRealtimeEventPublisher publisher = new StompRealtimeEventPublisher(messagingTemplate);
        TransactionTemplate transactions = transactionTemplate();
        RealtimeEvent event = RealtimeEvent.of("chat.message.created", Map.of("messageId", 10L));
        List<Long> recipients = new ArrayList<>(List.of(42L));

        transactions.executeWithoutResult(status -> {
            publisher.publishAfterCommit(recipients, "chat", event);
            recipients.add(84L);
            verifyNoInteractions(messagingTemplate);
        });

        verify(messagingTemplate).convertAndSendToUser("42", "/queue/chat", event);
        verify(messagingTemplate, never()).convertAndSendToUser("84", "/queue/chat", event);
    }

    private Message<byte[]> connectMessage(String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (authorization != null) {
            accessor.addNativeHeader("Authorization", authorization);
        }
        return org.springframework.messaging.support.MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private TransactionTemplate transactionTemplate() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource("jdbc:h2:mem:websocket-events;DB_CLOSE_DELAY=-1", "sa", "");
        return new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }
}

package com.onestroke.onestroke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.onestroke.onestroke.realtime.RealtimeEvent;
import com.onestroke.onestroke.realtime.StompRealtimeEventPublisher;
import com.onestroke.onestroke.security.JwtProperties;
import com.onestroke.onestroke.security.JwtService;
import com.onestroke.onestroke.security.WebSocketAuthInterceptor;
import java.util.List;
import java.util.Map;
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
        RealtimeEvent event = RealtimeEvent.of("notification.created", Map.of("notificationId", 3L));

        publisher.publishAfterCommit(List.of(42L), "notifications", event);

        verify(messagingTemplate).convertAndSendToUser("42", "/queue/notifications", event);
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

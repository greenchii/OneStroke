package com.onestroke.onestroke.realtime;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@RequiredArgsConstructor
public class StompRealtimeEventPublisher implements RealtimeEventPublisher {

    private static final Set<String> SUPPORTED_QUEUES = Set.of("chat", "notifications", "friends");

    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public void publishAfterCommit(Collection<Long> userIds, String queue, RealtimeEvent event) {
        if (!SUPPORTED_QUEUES.contains(queue)) {
            throw new IllegalArgumentException("Unsupported realtime queue: " + queue);
        }
        List<Long> recipients = List.copyOf(userIds);
        Runnable send = () -> recipients.forEach(userId -> messagingTemplate.convertAndSendToUser(
                userId.toString(), "/queue/" + queue, event));

        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
            return;
        }

        send.run();
    }
}

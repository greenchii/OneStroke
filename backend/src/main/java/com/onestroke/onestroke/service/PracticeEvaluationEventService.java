package com.onestroke.onestroke.service;

import com.onestroke.onestroke.vo.PracticeEvaluationVo;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class PracticeEvaluationEventService {

    private static final long STREAM_TIMEOUT_MS = 5 * 60 * 1000L;

    private final PracticeEvaluationService evaluationService;
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<Subscription>> subscriptions =
            new ConcurrentHashMap<>();

    public PracticeEvaluationEventService(PracticeEvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    public SseEmitter subscribe(Long userId, String taskId) {
        PracticeEvaluationVo initial = evaluationService.getEvaluation(userId, taskId);
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        Subscription subscription = new Subscription(userId, taskId, emitter);

        if (isTerminal(initial)) {
            send(subscription, initial);
            return emitter;
        }

        subscriptions.computeIfAbsent(taskId, ignored -> new CopyOnWriteArrayList<>()).add(subscription);
        emitter.onCompletion(() -> remove(subscription));
        emitter.onTimeout(() -> {
            remove(subscription);
            emitter.complete();
        });
        emitter.onError(ignored -> remove(subscription));

        // Register first, then re-read. A state change racing with subscription is either
        // delivered by publish() or observed by this snapshot (duplicates are harmless).
        send(subscription, evaluationService.getEvaluation(userId, taskId));
        return emitter;
    }

    public void publish(Long userId, String taskId) {
        CopyOnWriteArrayList<Subscription> taskSubscriptions = subscriptions.get(taskId);
        if (taskSubscriptions == null || taskSubscriptions.isEmpty()) {
            return;
        }
        PracticeEvaluationVo snapshot = evaluationService.getEvaluation(userId, taskId);
        taskSubscriptions.stream()
                .filter(subscription -> subscription.userId().equals(userId))
                .forEach(subscription -> send(subscription, snapshot));
    }

    private void send(Subscription subscription, PracticeEvaluationVo snapshot) {
        try {
            subscription.emitter().send(SseEmitter.event()
                    .name(eventName(snapshot.getStatus()))
                    .id(snapshot.getTaskId() + ":" + snapshot.getStatus() + ":" + snapshot.getAttemptCount())
                    .reconnectTime(1000)
                    .data(snapshot));
            if (isTerminal(snapshot)) {
                remove(subscription);
                subscription.emitter().complete();
            }
        } catch (IOException | IllegalStateException exception) {
            remove(subscription);
            subscription.emitter().completeWithError(exception);
        }
    }

    private String eventName(String status) {
        if ("succeeded".equals(status)) {
            return "completed";
        }
        if ("failed".equals(status)) {
            return "failed";
        }
        return "status";
    }

    private boolean isTerminal(PracticeEvaluationVo snapshot) {
        return "succeeded".equals(snapshot.getStatus()) || "failed".equals(snapshot.getStatus());
    }

    private void remove(Subscription subscription) {
        subscriptions.computeIfPresent(subscription.taskId(), (ignored, taskSubscriptions) -> {
            taskSubscriptions.remove(subscription);
            return taskSubscriptions.isEmpty() ? null : taskSubscriptions;
        });
    }

    private record Subscription(Long userId, String taskId, SseEmitter emitter) {
    }
}

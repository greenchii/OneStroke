package com.onestroke.onestroke.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
@EnableScheduling
@RequiredArgsConstructor
public class PracticeEvaluationWorker {
    private final PracticeEvaluationProcessor processor;

    @Scheduled(fixedDelay = 1000)
    public void processDueTasks() {
        for (int processed = 0; processed < 10 && processor.processNext(); processed++) {
            // Drain a bounded batch so one scheduler tick cannot monopolize the worker thread.
        }
    }
}

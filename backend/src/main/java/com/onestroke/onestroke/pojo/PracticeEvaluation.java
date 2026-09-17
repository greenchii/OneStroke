package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class PracticeEvaluation {
    private Long id;
    private String taskId;
    private String idempotencyKey;
    private Long userId;
    private Long practiceId;
    private String courseId;
    private String status;
    private String targetChar;
    private String targetStyleId;
    private String referenceId;
    private String modelTaskId;
    private Integer canvasWidth;
    private Integer canvasHeight;
    private String imageUrl;
    private String strokesJson;
    private Integer schemaVersion;
    private String modelVersion;
    private String capabilitiesJson;
    private String resultJson;
    private String rawResultJson;
    private String assetUrlsJson;
    private String errorCode;
    private String errorMessage;
    private Integer latencyMs;
    private Integer attemptCount;
    private Integer maxAttempts;
    private LocalDateTime nextAttemptAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

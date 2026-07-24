package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class PracticeEvaluation {
    private Long id;
    private String taskId;
    private Long userId;
    private Long practiceId;
    private String status;
    private String targetChar;
    private String targetStyleId;
    private String referenceId;
    private Integer canvasWidth;
    private Integer canvasHeight;
    private String imageUrl;
    private String strokesJson;
    private Integer schemaVersion;
    private String modelVersion;
    private String capabilitiesJson;
    private String resultJson;
    private String errorCode;
    private String errorMessage;
    private Integer latencyMs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

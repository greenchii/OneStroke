package com.onestroke.onestroke.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import lombok.Data;

@Data
public class PracticeEvaluationVo {
    @JsonProperty("task_id")
    private String taskId;

    @JsonProperty("practice_id")
    private String practiceId;

    private String status;

    @JsonProperty("schema_version")
    private Integer schemaVersion;

    @JsonProperty("model_version")
    private String modelVersion;

    @JsonProperty("target_char")
    private String targetChar;

    @JsonProperty("target_style_id")
    private String targetStyleId;

    private Map<String, Object> capabilities;
    private Map<String, Object> result;

    @JsonProperty("latency_ms")
    private Integer latencyMs;

    @JsonProperty("error_code")
    private String errorCode;

    @JsonProperty("error_message")
    private String errorMessage;
}

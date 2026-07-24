package com.onestroke.onestroke.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PracticeEvaluationCreateVo {
    @JsonProperty("task_id")
    private String taskId;

    @JsonProperty("practice_id")
    private String practiceId;

    private String status;

    @JsonProperty("poll_after_ms")
    private Integer pollAfterMs;
}

package com.onestroke.onestroke.model;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ModelPracticeAnalysisResult(
        @JsonProperty("task_id") String taskId,
        @JsonProperty("practice_id") String practiceId,
        String status,
        @JsonProperty("schema_version") Integer schemaVersion,
        @JsonProperty("model_version") String modelVersion,
        Map<String, Object> course,
        Map<String, Object> reference,
        Map<String, Object> scores,
        List<Map<String, Object>> feedback,
        Map<String, Object> capabilities,
        @JsonProperty("overlay_url") String overlayUrl,
        @JsonProperty("alignment_overlay_url") String alignmentOverlayUrl,
        @JsonIgnore Map<String, Object> extensions,
        @JsonIgnore String rawJson
) {
    public ModelPracticeAnalysisResult {
        if (extensions == null) {
            extensions = new LinkedHashMap<>();
        }
    }

    public ModelPracticeAnalysisResult(
            String taskId,
            String practiceId,
            String status,
            Integer schemaVersion,
            String modelVersion,
            Map<String, Object> course,
            Map<String, Object> reference,
            Map<String, Object> scores,
            List<Map<String, Object>> feedback,
            Map<String, Object> capabilities,
            String overlayUrl,
            String alignmentOverlayUrl,
            Map<String, Object> extensions) {
        this(taskId, practiceId, status, schemaVersion, modelVersion, course, reference, scores,
                feedback, capabilities, overlayUrl, alignmentOverlayUrl, extensions, null);
    }

    public ModelPracticeAnalysisResult withRawJson(String value) {
        return new ModelPracticeAnalysisResult(taskId, practiceId, status, schemaVersion, modelVersion,
                course, reference, scores, feedback, capabilities, overlayUrl, alignmentOverlayUrl,
                extensions, value);
    }

    @JsonAnyGetter
    public Map<String, Object> any() {
        return extensions;
    }

    @JsonAnySetter
    public void putExtension(String key, Object value) {
        extensions.put(key, value);
    }
}

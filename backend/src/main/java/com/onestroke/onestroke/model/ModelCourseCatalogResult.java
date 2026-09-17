package com.onestroke.onestroke.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ModelCourseCatalogResult(
        @JsonProperty("schema_version") Integer schemaVersion,
        List<Course> courses
) {
    public record Course(
            @JsonProperty("course_id") String courseId,
            @JsonProperty("display_name") String displayName,
            @JsonProperty("style_id") String styleId,
            @JsonProperty("source_dataset") String sourceDataset,
            @JsonProperty("source_license") String sourceLicense,
            String status,
            Boolean enabled,
            @JsonProperty("scoring_label") String scoringLabel,
            @JsonProperty("supported_character_count") Integer supportedCharacterCount,
            @JsonProperty("cache_available") Boolean cacheAvailable,
            List<CharacterEntry> characters
    ) {
    }

    public record CharacterEntry(
            @JsonProperty("target_char") String targetChar,
            @JsonProperty("reference_id") String referenceId
    ) {
    }
}

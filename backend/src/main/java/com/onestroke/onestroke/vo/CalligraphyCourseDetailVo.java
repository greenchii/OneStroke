package com.onestroke.onestroke.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record CalligraphyCourseDetailVo(
        @JsonProperty("course_id") String courseId,
        @JsonProperty("display_name") String displayName,
        @JsonProperty("style_id") String styleId,
        @JsonProperty("source_dataset") String sourceDataset,
        @JsonProperty("source_license") String sourceLicense,
        String status,
        @JsonProperty("scoring_label") String scoringLabel,
        @JsonProperty("supported_character_count") Integer supportedCharacterCount,
        List<CalligraphyCourseCharacterVo> characters
) {
}

package com.onestroke.onestroke.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CalligraphyCourseCharacterVo(
        @JsonProperty("target_char") String targetChar,
        @JsonProperty("display_order") Integer displayOrder,
        @JsonProperty("reference_asset_url") String referenceAssetUrl
) {
}

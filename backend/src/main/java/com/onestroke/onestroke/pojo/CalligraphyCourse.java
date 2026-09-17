package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class CalligraphyCourse {
    private String courseId;
    private String displayName;
    private String styleId;
    private String sourceDataset;
    private String sourceLicense;
    private String courseStatus;
    private Boolean enabled;
    private String scoringLabel;
    private Integer schemaVersion;
    private Integer supportedCharacterCount;
    private Boolean cacheAvailable;
    private LocalDateTime catalogSyncedAt;
}

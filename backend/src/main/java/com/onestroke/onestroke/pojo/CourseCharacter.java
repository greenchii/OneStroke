package com.onestroke.onestroke.pojo;

import lombok.Data;

@Data
public class CourseCharacter {
    private String courseId;
    private String targetChar;
    private String referenceId;
    private Integer displayOrder;
    private Boolean enabled;
    private String referenceAssetUrl;
}

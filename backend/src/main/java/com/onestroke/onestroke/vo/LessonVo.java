package com.onestroke.onestroke.vo;

import lombok.Data;

@Data
public class LessonVo {
    private Long id;
    private Long courseId;
    private String title;
    private Integer duration;
    private String status;
    private String glyph;
}

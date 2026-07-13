package com.onestroke.onestroke.vo;

import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

@Data
public class CourseDetailVo {
    private Long id;
    private String title;
    private String glyph;
    private String style;
    private String age;
    private String level;
    private Integer learned;
    private String color;
    private String teacher;
    private Integer students;
    private BigDecimal rating;
    private String desc;
    private List<LessonVo> lessons;
    private List<ReviewVo> reviews;
    private List<String> benefits;
}

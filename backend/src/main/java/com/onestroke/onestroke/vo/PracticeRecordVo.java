package com.onestroke.onestroke.vo;

import lombok.Data;

@Data
public class PracticeRecordVo {
    private Long id;
    private String title;
    private String date;
    private String course;
    private String image;
    private String summary;
    private String teacherComment;
}

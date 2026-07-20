package com.onestroke.onestroke.vo;

import java.util.List;
import lombok.Data;

@Data
public class AssignmentSubmissionVo {
    private Long id;
    private String image;
    private List<String> images;
    private String note;
    private String status;
    private Integer score;
    private String submittedAt;
}

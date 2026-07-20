package com.onestroke.onestroke.vo;

import java.util.List;
import lombok.Data;

@Data
public class AssignmentDetailVo {
    private Long id;
    private String title;
    private String description;
    private List<String> requirements;
    private String sampleTitle;
    private String sampleImage;
    private String sampleDescription;
    private String dueAt;
    private AssignmentSubmissionVo submission;
}

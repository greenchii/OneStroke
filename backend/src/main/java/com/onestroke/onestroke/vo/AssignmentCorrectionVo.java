package com.onestroke.onestroke.vo;

import java.util.List;
import lombok.Data;

@Data
public class AssignmentCorrectionVo {
    private Long assignmentId;
    private String title;
    private AssignmentSubmissionVo submission;
    private Integer score;
    private String aiLevel;
    private List<String> annotations;
    private String teacherName;
    private String teacherAvatar;
    private String teacherComment;
    private String correctedAt;
}

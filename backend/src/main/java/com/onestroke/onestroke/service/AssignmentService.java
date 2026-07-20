package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.AssignmentSubmitRequest;
import com.onestroke.onestroke.vo.AssignmentCorrectionVo;
import com.onestroke.onestroke.vo.AssignmentDetailVo;
import com.onestroke.onestroke.vo.AssignmentVo;
import java.util.List;

public interface AssignmentService {
    List<AssignmentVo> listAssignments(Long userId, String status);

    AssignmentDetailVo getAssignment(Long userId, Long assignmentId);

    AssignmentDetailVo submitAssignment(Long userId, Long assignmentId, AssignmentSubmitRequest request);

    AssignmentCorrectionVo getCorrection(Long userId, Long assignmentId);

    AssignmentCorrectionVo getSubmissionCorrection(Long userId, Long submissionId);
}

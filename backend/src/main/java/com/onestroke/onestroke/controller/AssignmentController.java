package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.AssignmentSubmitRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.AssignmentService;
import com.onestroke.onestroke.vo.AssignmentCorrectionVo;
import com.onestroke.onestroke.vo.AssignmentDetailVo;
import com.onestroke.onestroke.vo.AssignmentVo;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/assignments")
public class AssignmentController {

    private final AssignmentService assignmentService;

    @GetMapping
    public ApiResponse<List<AssignmentVo>> listAssignments(@RequestParam(required = false) String status) {
        return ApiResponse.ok(assignmentService.listAssignments(SecurityUtils.currentUserId(), status));
    }

    @GetMapping("/{id}")
    public ApiResponse<AssignmentDetailVo> getAssignment(@PathVariable Long id) {
        return ApiResponse.ok(assignmentService.getAssignment(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/{id}/submissions")
    public ApiResponse<AssignmentDetailVo> submitAssignment(
            @PathVariable Long id,
            @Valid @RequestBody AssignmentSubmitRequest request) {
        return ApiResponse.ok(assignmentService.submitAssignment(SecurityUtils.currentUserId(), id, request));
    }

    @GetMapping("/{id}/correction")
    public ApiResponse<AssignmentCorrectionVo> getCorrection(@PathVariable Long id) {
        return ApiResponse.ok(assignmentService.getCorrection(SecurityUtils.currentUserId(), id));
    }

    @GetMapping("/submissions/{submissionId}/correction")
    public ApiResponse<AssignmentCorrectionVo> getSubmissionCorrection(@PathVariable Long submissionId) {
        return ApiResponse.ok(assignmentService.getSubmissionCorrection(SecurityUtils.currentUserId(), submissionId));
    }
}

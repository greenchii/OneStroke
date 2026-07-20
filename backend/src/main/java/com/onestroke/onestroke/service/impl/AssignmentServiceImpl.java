package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.dto.AssignmentSubmitRequest;
import com.onestroke.onestroke.mapper.AssignmentMapper;
import com.onestroke.onestroke.pojo.Assignment;
import com.onestroke.onestroke.pojo.AssignmentSubmission;
import com.onestroke.onestroke.service.AssignmentService;
import com.onestroke.onestroke.vo.AssignmentCorrectionVo;
import com.onestroke.onestroke.vo.AssignmentDetailVo;
import com.onestroke.onestroke.vo.AssignmentSubmissionVo;
import com.onestroke.onestroke.vo.AssignmentVo;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AssignmentServiceImpl implements AssignmentService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AssignmentMapper assignmentMapper;

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentVo> listAssignments(Long userId, String status) {
        return assignmentMapper.findAll().stream()
                .map(assignment -> toListVo(assignment, assignmentMapper.findSubmission(assignment.getId(), userId)))
                .filter(assignment -> !StringUtils.hasText(status) || status.equals(assignment.getStatus()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentDetailVo getAssignment(Long userId, Long assignmentId) {
        Assignment assignment = findAssignment(assignmentId);
        return toDetailVo(assignment, assignmentMapper.findSubmission(assignmentId, userId));
    }

    @Override
    @Transactional
    public AssignmentDetailVo submitAssignment(Long userId, Long assignmentId, AssignmentSubmitRequest request) {
        Assignment assignment = findAssignment(assignmentId);
        AssignmentSubmission submission = assignmentMapper.findSubmission(assignmentId, userId);
        if (submission == null) {
            submission = new AssignmentSubmission();
            submission.setAssignmentId(assignmentId);
            submission.setUserId(userId);
            applySubmitRequest(submission, request);
            assignmentMapper.insertSubmission(submission);
        } else {
            applySubmitRequest(submission, request);
            assignmentMapper.updateSubmission(submission);
        }
        return toDetailVo(assignment, assignmentMapper.findSubmission(assignmentId, userId));
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentCorrectionVo getCorrection(Long userId, Long assignmentId) {
        Assignment assignment = findAssignment(assignmentId);
        AssignmentSubmission submission = assignmentMapper.findSubmission(assignmentId, userId);
        if (submission == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Assignment submission not found");
        }
        return toCorrectionVo(assignment, submission);
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentCorrectionVo getSubmissionCorrection(Long userId, Long submissionId) {
        AssignmentSubmission submission = assignmentMapper.findSubmissionByIdAndUserId(submissionId, userId);
        if (submission == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Assignment submission not found");
        }
        Assignment assignment = findAssignment(submission.getAssignmentId());
        return toCorrectionVo(assignment, submission);
    }

    private AssignmentCorrectionVo toCorrectionVo(Assignment assignment, AssignmentSubmission submission) {
        AssignmentCorrectionVo vo = new AssignmentCorrectionVo();
        vo.setAssignmentId(assignment.getId());
        vo.setTitle(assignment.getTitle());
        vo.setSubmission(toSubmissionVo(submission));
        vo.setScore(submission.getScore());
        vo.setAiLevel(submission.getAiLevel());
        vo.setAnnotations(splitLines(submission.getAnnotations()));
        vo.setTeacherName(submission.getTeacherName());
        vo.setTeacherAvatar(submission.getTeacherAvatar());
        vo.setTeacherComment(submission.getTeacherComment());
        vo.setCorrectedAt(format(submission.getCorrectedAt()));
        return vo;
    }

    private Assignment findAssignment(Long assignmentId) {
        Assignment assignment = assignmentMapper.findById(assignmentId);
        if (assignment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Assignment not found");
        }
        return assignment;
    }

    private void applySubmitRequest(AssignmentSubmission submission, AssignmentSubmitRequest request) {
        submission.setImage(request.getImage());
        submission.setImages(joinImages(request));
        submission.setNote(request.getNote());
        submission.setStatus("submitted");
        submission.setScore(null);
        submission.setAiLevel(null);
        submission.setAnnotations(null);
        submission.setTeacherName(null);
        submission.setTeacherAvatar(null);
        submission.setTeacherComment(null);
        submission.setCorrectedAt(null);
    }

    private String joinImages(AssignmentSubmitRequest request) {
        List<String> images = new ArrayList<>();
        if (request.getImages() != null) {
            images.addAll(request.getImages().stream().filter(StringUtils::hasText).toList());
        }
        if (images.isEmpty() && StringUtils.hasText(request.getImage())) {
            images.add(request.getImage());
        }
        return String.join(",", images);
    }

    private AssignmentVo toListVo(Assignment assignment, AssignmentSubmission submission) {
        AssignmentVo vo = new AssignmentVo();
        vo.setId(assignment.getId());
        vo.setTitle(assignment.getTitle());
        vo.setDescription(assignment.getDescription());
        vo.setDueAt(format(assignment.getDueAt()));
        vo.setStatus(submission == null ? "pending" : submission.getStatus());
        vo.setSubmittedAt(submission == null ? null : format(submission.getSubmittedAt()));
        vo.setScore(submission == null ? null : submission.getScore());
        return vo;
    }

    private AssignmentDetailVo toDetailVo(Assignment assignment, AssignmentSubmission submission) {
        AssignmentDetailVo vo = new AssignmentDetailVo();
        vo.setId(assignment.getId());
        vo.setTitle(assignment.getTitle());
        vo.setDescription(assignment.getDescription());
        vo.setRequirements(splitLines(assignment.getRequirements()));
        vo.setSampleTitle(assignment.getSampleTitle());
        vo.setSampleImage(assignment.getSampleImage());
        vo.setSampleDescription(assignment.getSampleDescription());
        vo.setDueAt(format(assignment.getDueAt()));
        vo.setSubmission(toSubmissionVo(submission));
        return vo;
    }

    private AssignmentSubmissionVo toSubmissionVo(AssignmentSubmission submission) {
        if (submission == null) {
            return null;
        }
        AssignmentSubmissionVo vo = new AssignmentSubmissionVo();
        vo.setId(submission.getId());
        vo.setImage(submission.getImage());
        vo.setImages(splitCsv(submission.getImages()));
        vo.setNote(submission.getNote());
        vo.setStatus(submission.getStatus());
        vo.setScore(submission.getScore());
        vo.setSubmittedAt(format(submission.getSubmittedAt()));
        return vo;
    }

    private List<String> splitLines(String value) {
        if (!StringUtils.hasText(value)) {
            return List.of();
        }
        return value.lines().filter(StringUtils::hasText).toList();
    }

    private List<String> splitCsv(String value) {
        if (!StringUtils.hasText(value)) {
            return List.of();
        }
        return List.of(value.split(","));
    }

    private String format(java.time.LocalDateTime value) {
        return value == null ? null : DATE_TIME_FORMATTER.format(value);
    }
}

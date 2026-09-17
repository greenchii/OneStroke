package com.onestroke.onestroke.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.mapper.PracticeEvaluationMapper;
import com.onestroke.onestroke.mapper.PracticeRecordMapper;
import com.onestroke.onestroke.pojo.PracticeEvaluation;
import com.onestroke.onestroke.service.CalligraphyCourseCatalogService;
import com.onestroke.onestroke.service.FileStorageService;
import com.onestroke.onestroke.service.PracticeEvaluationService;
import com.onestroke.onestroke.vo.FileUploadVo;
import com.onestroke.onestroke.vo.PracticeEvaluationAssetVo;
import com.onestroke.onestroke.vo.PracticeEvaluationCreateVo;
import com.onestroke.onestroke.vo.PracticeEvaluationVo;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class PracticeEvaluationServiceImpl implements PracticeEvaluationService {

    private static final int SCHEMA_VERSION = 1;
    private static final int POLL_AFTER_MS = 1000;
    private static final Set<String> SUPPORTED_EVALUATION_IMAGE_TYPES = Set.of("image/png", "image/jpeg");

    private final PracticeEvaluationMapper practiceEvaluationMapper;
    private final PracticeRecordMapper practiceRecordMapper;
    private final CalligraphyCourseCatalogService calligraphyCourseCatalogService;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Override
    public PracticeEvaluationCreateVo createEvaluation(
            Long userId,
            MultipartFile image,
            String practiceId,
            String targetChar,
            String targetStyleId,
            String courseId,
            String referenceId,
            Integer canvasWidth,
            Integer canvasHeight,
            String strokesJson) {
        Long parsedPracticeId = parsePracticeId(practiceId);
        validateEvaluationImage(image);
        validateRequired(targetChar, "Target char is required");
        validateRequired(courseId, "Course id is required for model practice analysis");
        if (referenceId != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "reference_id must not be supplied by the client");
        }
        String resolvedCourseId = courseId.trim();
        validateCanvasSize(canvasWidth, canvasHeight);
        calligraphyCourseCatalogService.validatePracticeSelection(
                resolvedCourseId,
                targetChar.trim(),
                blankToNull(targetStyleId)
        );
        if (practiceRecordMapper.findByIdAndUserId(parsedPracticeId, userId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice record not found");
        }

        PracticeEvaluation existing = practiceEvaluationMapper.findByPracticeIdAndUserId(parsedPracticeId, userId);
        if (existing != null) {
            if ("failed".equals(existing.getStatus())) {
                practiceEvaluationMapper.resetFailedToPending(existing.getId());
                practiceRecordMapper.updateAnalysisStatus(parsedPracticeId, "pending", null);
                existing.setStatus("pending");
            }
            return createVo(existing);
        }

        FileUploadVo uploadedImage = fileStorageService.upload(image, "practice");
        PracticeEvaluation evaluation = new PracticeEvaluation();
        evaluation.setTaskId(newTaskId());
        evaluation.setIdempotencyKey(userId + ":" + parsedPracticeId);
        evaluation.setUserId(userId);
        evaluation.setPracticeId(parsedPracticeId);
        evaluation.setCourseId(resolvedCourseId);
        evaluation.setStatus("pending");
        evaluation.setTargetChar(targetChar.trim());
        evaluation.setTargetStyleId(blankToNull(targetStyleId));
        evaluation.setCanvasWidth(canvasWidth);
        evaluation.setCanvasHeight(canvasHeight);
        evaluation.setImageUrl(uploadedImage.url());
        evaluation.setStrokesJson(blankToNull(strokesJson));
        evaluation.setSchemaVersion(SCHEMA_VERSION);
        evaluation.setCapabilitiesJson("{}");
        evaluation.setResultJson("{}");
        evaluation.setAssetUrlsJson("{}");
        evaluation.setLatencyMs(0);
        evaluation.setAttemptCount(0);
        evaluation.setMaxAttempts(3);
        evaluation.setNextAttemptAt(java.time.LocalDateTime.now(clock));
        try {
            practiceEvaluationMapper.insert(evaluation);
            practiceRecordMapper.updateAnalysisContext(
                    parsedPracticeId, userId, resolvedCourseId, targetChar.trim(),
                    blankToNull(targetStyleId), uploadedImage.url());
            return createVo(evaluation);
        } catch (DuplicateKeyException exception) {
            try {
                fileStorageService.delete(uploadedImage.url());
            } catch (BusinessException ignored) {
                // Cleanup is best effort; idempotent task lookup must still succeed.
            }
            PracticeEvaluation concurrent = practiceEvaluationMapper.findByPracticeIdAndUserId(parsedPracticeId, userId);
            if (concurrent == null) {
                throw exception;
            }
            return createVo(concurrent);
        }
    }

    private void validateEvaluationImage(MultipartFile image) {
        if (image == null || image.isEmpty() || !SUPPORTED_EVALUATION_IMAGE_TYPES.contains(image.getContentType())) {
            throw invalidEvaluationImage();
        }
        try {
            if (ImageIO.read(new ByteArrayInputStream(image.getBytes())) == null) {
                throw invalidEvaluationImage();
            }
        } catch (IOException exception) {
            throw invalidEvaluationImage();
        }
    }

    @Override
    public PracticeEvaluationVo getEvaluation(Long userId, String taskId) {
        PracticeEvaluation evaluation = practiceEvaluationMapper.findByTaskIdAndUserId(taskId, userId);
        if (evaluation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice evaluation not found");
        }
        PracticeEvaluationVo vo = new PracticeEvaluationVo();
        vo.setTaskId(evaluation.getTaskId());
        vo.setPracticeId(evaluation.getPracticeId().toString());
        vo.setCourseId(evaluation.getCourseId());
        vo.setStatus(evaluation.getStatus());
        vo.setSchemaVersion(evaluation.getSchemaVersion());
        vo.setModelVersion(evaluation.getModelVersion());
        vo.setTargetChar(evaluation.getTargetChar());
        vo.setTargetStyleId(evaluation.getTargetStyleId());
        vo.setCapabilities(fromJson(evaluation.getCapabilitiesJson()));
        vo.setResult(publicResult(fromJson(evaluation.getResultJson())));
        vo.setLatencyMs(evaluation.getLatencyMs());
        vo.setAttemptCount(evaluation.getAttemptCount());
        vo.setMaxAttempts(evaluation.getMaxAttempts());
        if ("pending".equals(evaluation.getStatus())
                && evaluation.getAttemptCount() != null
                && evaluation.getMaxAttempts() != null
                && evaluation.getAttemptCount() < evaluation.getMaxAttempts()) {
            vo.setNextAttemptAt(evaluation.getNextAttemptAt());
        }
        vo.setErrorCode(evaluation.getErrorCode());
        vo.setErrorMessage(evaluation.getErrorMessage());
        return vo;
    }

    private Map<String, Object> publicResult(Map<String, Object> result) {
        Map<String, Object> publicResult = new LinkedHashMap<>(result);
        publicResult.remove("_model_asset_urls");
        return publicResult;
    }

    @Override
    public PracticeEvaluationAssetVo getEvaluationAsset(Long userId, String taskId, String assetName) {
        PracticeEvaluation evaluation = practiceEvaluationMapper.findByTaskIdAndUserId(taskId, userId);
        if (evaluation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice evaluation not found");
        }
        Map<String, Object> urls = fromJson(evaluation.getAssetUrlsJson());
        if (!urls.containsKey(assetName)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice evaluation asset not found");
        }
        String url = String.valueOf(urls.get(assetName));
        String contentType = url.toLowerCase().endsWith(".jpg") || url.toLowerCase().endsWith(".jpeg")
                ? "image/jpeg" : "image/png";
        return new PracticeEvaluationAssetVo(fileStorageService.read(url), contentType);
    }

    private Long parsePracticeId(String practiceId) {
        validateRequired(practiceId, "Practice id is required");
        try {
            return Long.parseLong(practiceId);
        } catch (NumberFormatException exception) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Practice id must be numeric");
        }
    }

    private void validateCanvasSize(Integer canvasWidth, Integer canvasHeight) {
        if (canvasWidth == null && canvasHeight == null) {
            return;
        }
        if (canvasWidth == null || canvasHeight == null || canvasWidth <= 0 || canvasHeight <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Canvas size is invalid");
        }
    }

    private PracticeEvaluationCreateVo createVo(PracticeEvaluation evaluation) {
        return new PracticeEvaluationCreateVo(
                evaluation.getTaskId(),
                evaluation.getPracticeId().toString(),
                evaluation.getStatus(),
                POLL_AFTER_MS);
    }


    private BusinessException invalidEvaluationImage() {
        return new BusinessException(ErrorCode.BAD_REQUEST, "图片为空、损坏或格式不支持，请重新书写。");
    }

    private void validateRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, message);
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String newTaskId() {
        String date = LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return "eval_%s_%s".formatted(date, suffix);
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    private Map<String, Object> fromJson(String value) {
        try {
            return objectMapper.readValue(value, new TypeReference<>() {
            });
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }
}

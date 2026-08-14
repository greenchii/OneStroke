package com.onestroke.onestroke.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.mapper.PracticeEvaluationMapper;
import com.onestroke.onestroke.mapper.PracticeRecordMapper;
import com.onestroke.onestroke.model.ModelApiException;
import com.onestroke.onestroke.model.ModelApiProperties;
import com.onestroke.onestroke.model.ModelPracticeAsset;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.model.ModelPracticeAnalysisResult;
import com.onestroke.onestroke.pojo.PracticeEvaluation;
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
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class PracticeEvaluationServiceImpl implements PracticeEvaluationService {

    private static final int SCHEMA_VERSION = 1;
    private static final int POLL_AFTER_MS = 1000;
    private static final Map<String, String> STYLE_TO_COURSE_ID = Map.of(
            "ouyang_xun_regular_calli_tongji_beta", "ouyang_xun_regular_100_beta",
            "wang_xizhi_running_calli_tongji_beta", "wang_xizhi_running_100_beta"
    );
    private static final Set<String> SUPPORTED_EVALUATION_IMAGE_TYPES = Set.of("image/png", "image/jpeg");

    private final PracticeEvaluationMapper practiceEvaluationMapper;
    private final PracticeRecordMapper practiceRecordMapper;
    private final FileStorageService fileStorageService;
    private final ModelPracticeAnalysisClient modelPracticeAnalysisClient;
    private final ModelApiProperties modelApiProperties;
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
        validateRequired(targetStyleId, "Target style id is required");
        String resolvedCourseId = resolveCourseId(courseId, targetStyleId);
        validateCanvasSize(canvasWidth, canvasHeight);
        if (practiceRecordMapper.findByIdAndUserId(parsedPracticeId, userId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice record not found");
        }

        FileUploadVo uploadedImage = fileStorageService.upload(image, "practice");
        long startedAt = System.nanoTime();
        ModelPracticeAnalysisResult modelResult = analyzeWithModel(image, parsedPracticeId, resolvedCourseId, targetChar.trim());
        String taskId = modelResult.taskId() == null || modelResult.taskId().isBlank() ? newTaskId() : modelResult.taskId();
        PracticeEvaluation evaluation = new PracticeEvaluation();
        evaluation.setTaskId(taskId);
        evaluation.setUserId(userId);
        evaluation.setPracticeId(parsedPracticeId);
        evaluation.setStatus(blankToDefault(modelResult.status(), "succeeded"));
        evaluation.setTargetChar(targetChar.trim());
        evaluation.setTargetStyleId(targetStyleId.trim());
        evaluation.setReferenceId(referenceIdFrom(modelResult, referenceId));
        evaluation.setCanvasWidth(canvasWidth);
        evaluation.setCanvasHeight(canvasHeight);
        evaluation.setImageUrl(uploadedImage.url());
        evaluation.setStrokesJson(blankToNull(strokesJson));
        evaluation.setSchemaVersion(modelResult.schemaVersion() == null ? SCHEMA_VERSION : modelResult.schemaVersion());
        evaluation.setModelVersion(blankToDefault(modelResult.modelVersion(), "segformer-b2-v1"));
        evaluation.setCapabilitiesJson(toJson(mapOrEmpty(modelResult.capabilities())));
        evaluation.setResultJson(toJson(resultPayload(modelResult)));
        evaluation.setLatencyMs((int) Math.max(0, (System.nanoTime() - startedAt) / 1_000_000));
        practiceEvaluationMapper.insert(evaluation);

        return new PracticeEvaluationCreateVo(taskId, parsedPracticeId.toString(), evaluation.getStatus(), POLL_AFTER_MS);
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
        vo.setStatus(evaluation.getStatus());
        vo.setSchemaVersion(evaluation.getSchemaVersion());
        vo.setModelVersion(evaluation.getModelVersion());
        vo.setTargetChar(evaluation.getTargetChar());
        vo.setTargetStyleId(evaluation.getTargetStyleId());
        vo.setCapabilities(fromJson(evaluation.getCapabilitiesJson()));
        vo.setResult(publicResult(fromJson(evaluation.getResultJson())));
        vo.setLatencyMs(evaluation.getLatencyMs());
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
        Map<String, Object> result = fromJson(evaluation.getResultJson());
        Object modelUrls = result.get("_model_asset_urls");
        if (!(modelUrls instanceof Map<?, ?> urls) || !urls.containsKey(assetName)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice evaluation asset not found");
        }
        try {
            ModelPracticeAsset asset = modelPracticeAnalysisClient.fetchAsset(String.valueOf(urls.get(assetName)));
            return new PracticeEvaluationAssetVo(asset.body(), asset.contentType());
        } catch (ModelApiException exception) {
            throw new BusinessException(toErrorCode(exception.getHttpStatus()), exception.getMessage());
        }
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
        if (canvasWidth == null || canvasHeight == null || canvasWidth <= 0 || canvasHeight <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Canvas size is invalid");
        }
    }

    private String resolveCourseId(String courseId, String targetStyleId) {
        if (courseId != null && !courseId.isBlank()) {
            return courseId.trim();
        }
        String resolved = STYLE_TO_COURSE_ID.get(targetStyleId.trim());
        if (resolved != null) {
            return resolved;
        }
        if (modelApiProperties.defaultCourseId() != null && !modelApiProperties.defaultCourseId().isBlank()) {
            return modelApiProperties.defaultCourseId().trim();
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST, "Course id is required for model practice analysis");
    }

    private ModelPracticeAnalysisResult analyzeWithModel(
            MultipartFile image,
            Long practiceId,
            String courseId,
            String targetChar) {
        try {
            return modelPracticeAnalysisClient.analyze(image, practiceId.toString(), courseId, targetChar);
        } catch (ModelApiException exception) {
            throw new BusinessException(toErrorCode(exception.getHttpStatus()), exception.getMessage());
        }
    }

    private ErrorCode toErrorCode(int httpStatus) {
        if (httpStatus == 400) {
            return ErrorCode.BAD_REQUEST;
        }
        if (httpStatus == 401) {
            return ErrorCode.UNAUTHORIZED;
        }
        if (httpStatus == 403) {
            return ErrorCode.FORBIDDEN;
        }
        if (httpStatus == 409) {
            return ErrorCode.CONFLICT;
        }
        return ErrorCode.INTERNAL_ERROR;
    }

    private Map<String, Object> resultPayload(ModelPracticeAnalysisResult modelResult) {
        Map<String, Object> result = new LinkedHashMap<>();
        putIfNotNull(result, "task_id", modelResult.taskId());
        putIfNotNull(result, "practice_id", modelResult.practiceId());
        putIfNotNull(result, "status", modelResult.status());
        putIfNotNull(result, "schema_version", modelResult.schemaVersion());
        putIfNotNull(result, "model_version", modelResult.modelVersion());
        putIfNotNull(result, "course", modelResult.course());
        putIfNotNull(result, "reference", modelResult.reference());
        putIfNotNull(result, "scores", modelResult.scores());
        putIfNotNull(result, "feedback", modelResult.feedback());
        putIfNotNull(result, "overlay_url", proxyAssetUrl(modelResult.taskId(), "overlay", modelResult.overlayUrl()));
        putIfNotNull(result, "alignment_overlay_url", proxyAssetUrl(modelResult.taskId(), "alignment-overlay", modelResult.alignmentOverlayUrl()));
        result.putAll(modelResult.extensions());
        result.put("_model_asset_urls", modelAssetUrls(modelResult));
        return result;
    }

    private Map<String, String> modelAssetUrls(ModelPracticeAnalysisResult modelResult) {
        Map<String, String> urls = new LinkedHashMap<>();
        putAssetIfNotBlank(urls, "overlay", modelResult.overlayUrl());
        putAssetIfNotBlank(urls, "alignment-overlay", modelResult.alignmentOverlayUrl());
        return urls;
    }

    private void putAssetIfNotBlank(Map<String, String> urls, String key, String value) {
        if (value != null && !value.isBlank()) {
            urls.put(key, value);
        }
    }

    private String proxyAssetUrl(String taskId, String assetName, String originalUrl) {
        if (originalUrl == null || originalUrl.isBlank()) {
            return null;
        }
        return "/api/v1/practice-evaluations/%s/assets/%s".formatted(taskId, assetName);
    }

    private void putIfNotNull(Map<String, Object> result, String key, Object value) {
        if (value != null) {
            result.put(key, value);
        }
    }

    private Map<String, Object> mapOrEmpty(Map<String, Object> value) {
        return value == null ? Map.of() : value;
    }

    private String referenceIdFrom(ModelPracticeAnalysisResult modelResult, String fallback) {
        Object referenceId = modelResult.reference() == null ? null : modelResult.reference().get("reference_id");
        return referenceId == null ? blankToNull(fallback) : referenceId.toString();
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

    private String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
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

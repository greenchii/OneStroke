package com.onestroke.onestroke.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.mapper.PracticeEvaluationMapper;
import com.onestroke.onestroke.mapper.PracticeRecordMapper;
import com.onestroke.onestroke.pojo.PracticeEvaluation;
import com.onestroke.onestroke.service.FileStorageService;
import com.onestroke.onestroke.service.PracticeEvaluationService;
import com.onestroke.onestroke.vo.FileUploadVo;
import com.onestroke.onestroke.vo.PracticeEvaluationCreateVo;
import com.onestroke.onestroke.vo.PracticeEvaluationVo;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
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
    private static final String MODEL_VERSION = "mock-segformer-b2-v1";
    private static final List<String> CHANNELS = List.of("vec1", "vec2", "vec3", "vec4", "vec5", "keypoint");
    private static final Set<String> SUPPORTED_EVALUATION_IMAGE_TYPES = Set.of("image/png", "image/jpeg");

    private final PracticeEvaluationMapper practiceEvaluationMapper;
    private final PracticeRecordMapper practiceRecordMapper;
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
            String referenceId,
            Integer canvasWidth,
            Integer canvasHeight,
            String strokesJson) {
        Long parsedPracticeId = parsePracticeId(practiceId);
        validateEvaluationImage(image);
        validateRequired(targetChar, "Target char is required");
        validateRequired(targetStyleId, "Target style id is required");
        validateCanvasSize(canvasWidth, canvasHeight);
        if (practiceRecordMapper.findByIdAndUserId(parsedPracticeId, userId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice record not found");
        }

        FileUploadVo uploadedImage = fileStorageService.upload(image, "practice");
        String taskId = newTaskId();
        PracticeEvaluation evaluation = new PracticeEvaluation();
        evaluation.setTaskId(taskId);
        evaluation.setUserId(userId);
        evaluation.setPracticeId(parsedPracticeId);
        evaluation.setStatus("succeeded");
        evaluation.setTargetChar(targetChar.trim());
        evaluation.setTargetStyleId(targetStyleId.trim());
        evaluation.setReferenceId(blankToNull(referenceId));
        evaluation.setCanvasWidth(canvasWidth);
        evaluation.setCanvasHeight(canvasHeight);
        evaluation.setImageUrl(uploadedImage.url());
        evaluation.setStrokesJson(blankToNull(strokesJson));
        evaluation.setSchemaVersion(SCHEMA_VERSION);
        evaluation.setModelVersion(MODEL_VERSION);
        evaluation.setCapabilitiesJson(toJson(defaultCapabilities()));
        evaluation.setResultJson(toJson(defaultResult(taskId)));
        evaluation.setLatencyMs(0);
        practiceEvaluationMapper.insert(evaluation);

        return new PracticeEvaluationCreateVo(taskId, parsedPracticeId.toString(), "queued", POLL_AFTER_MS);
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
        vo.setResult(fromJson(evaluation.getResultJson()));
        vo.setLatencyMs(evaluation.getLatencyMs());
        vo.setErrorCode(evaluation.getErrorCode());
        vo.setErrorMessage(evaluation.getErrorMessage());
        return vo;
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

    private Map<String, Object> defaultCapabilities() {
        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("segmentation", true);
        capabilities.put("style_scoring", false);
        capabilities.put("natural_language_feedback", false);
        capabilities.put("stroke_order_analysis", false);
        return capabilities;
    }

    private Map<String, Object> defaultResult(String taskId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("channels", CHANNELS);
        result.put("thresholds", Map.of(
                "vec1", 0.5,
                "vec2", 0.5,
                "vec3", 0.5,
                "vec4", 0.5,
                "vec5", 0.5,
                "keypoint", 0.45));
        Map<String, String> maskAssets = new LinkedHashMap<>();
        for (String channel : CHANNELS) {
            maskAssets.put(channel, "/assets/evaluations/%s/%s.png".formatted(taskId, channel));
        }
        result.put("mask_assets", maskAssets);
        result.put("overlay_url", "/assets/evaluations/%s/overlay.png".formatted(taskId));
        result.put("annotations", List.of(
                Map.<String, Object>of(
                        "type", "stroke_hint",
                        "label", "横画保持平稳",
                        "severity", "info",
                        "x_pct", 38,
                        "y_pct", 35),
                Map.<String, Object>of(
                        "type", "structure_warning",
                        "label", "竖钩收笔再果断",
                        "severity", "warning",
                        "x_pct", 56,
                        "y_pct", 64),
                Map.<String, Object>of(
                        "type", "keypoint",
                        "label", "重心略向右",
                        "severity", "success",
                        "x_pct", 51,
                        "y_pct", 48)
        ));
        result.put("scores", null);
        result.put("feedback", List.of(Map.of(
                "type", "structure",
                "message", "Mock 分析完成：横画基本平稳，竖钩收笔可再果断。"
        )));
        return result;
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

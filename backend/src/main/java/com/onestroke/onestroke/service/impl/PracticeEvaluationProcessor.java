package com.onestroke.onestroke.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.mapper.PracticeEvaluationMapper;
import com.onestroke.onestroke.mapper.PracticeRecordMapper;
import com.onestroke.onestroke.model.ByteArrayMultipartFile;
import com.onestroke.onestroke.model.ModelApiException;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.model.ModelPracticeAnalysisResult;
import com.onestroke.onestroke.model.ModelPracticeAsset;
import com.onestroke.onestroke.pojo.PracticeEvaluation;
import com.onestroke.onestroke.service.FileStorageService;
import com.onestroke.onestroke.service.PracticeEvaluationEventService;
import com.onestroke.onestroke.vo.FileUploadVo;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PracticeEvaluationProcessor {

    private static final Duration STALE_AFTER = Duration.ofMinutes(10);
    private static final List<String> MASK_NAMES = List.of("vec1", "vec2", "vec3", "vec4", "vec5", "keypoint");

    private final PracticeEvaluationMapper mapper;
    private final PracticeRecordMapper practiceRecordMapper;
    private final FileStorageService storage;
    private final ModelPracticeAnalysisClient modelClient;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final PracticeEvaluationEventService eventService;

    public boolean processNext() {
        LocalDateTime now = LocalDateTime.now(clock);
        PracticeEvaluation candidate = mapper.findNextDue(now, now.minus(STALE_AFTER));
        if (candidate == null || mapper.claim(candidate.getId(), now, now.minus(STALE_AFTER)) != 1) {
            return false;
        }
        PracticeEvaluation task = mapper.findById(candidate.getId());
        practiceRecordMapper.updateAnalysisStatus(task.getPracticeId(), "running", null);
        eventService.publish(task.getUserId(), task.getTaskId());
        processClaimed(task);
        return true;
    }

    private void processClaimed(PracticeEvaluation task) {
        long started = System.nanoTime();
        try {
            byte[] original = storage.read(task.getImageUrl());
            String filename = task.getImageUrl().toLowerCase().endsWith(".jpg")
                    || task.getImageUrl().toLowerCase().endsWith(".jpeg") ? "practice.jpg" : "practice.png";
            String contentType = filename.endsWith(".jpg") ? "image/jpeg" : "image/png";
            ModelPracticeAnalysisResult result = modelClient.analyze(
                    new ByteArrayMultipartFile("image", filename, contentType, original),
                    task.getPracticeId().toString(), task.getCourseId(), task.getTargetChar());
            validateIdentity(task, result);
            complete(task, result, started);
        } catch (ModelApiException exception) {
            handleFailure(task, exception.getErrorCode(), safeMessage(exception), retryable(exception));
        } catch (ResponseMismatchException exception) {
            handleFailure(task, "MODEL_RESPONSE_MISMATCH", exception.getMessage(), false);
        } catch (RuntimeException exception) {
            log.warn("Practice analysis task {} failed", task.getTaskId(), exception);
            handleFailure(task, "ANALYSIS_PROCESSING_FAILED", "练习分析处理失败，请稍后重试。", false);
        }
    }

    private void complete(PracticeEvaluation task, ModelPracticeAnalysisResult result, long started) {
        Map<String, String> assetUrls = persistAssets(task.getTaskId(), result);
        Map<String, Object> publicResult = publicResult(result);
        publicResult.put("overlay_url", assetUrls.get("overlay"));
        publicResult.put("alignment_overlay_url", assetUrls.get("alignment-overlay"));
        Map<String, Object> segmentation = mutableMap(publicResult.get("segmentation"));
        Map<String, String> publicMasks = new LinkedHashMap<>();
        for (String mask : MASK_NAMES) {
            publicMasks.put(mask, assetUrls.get("mask-" + mask));
        }
        segmentation.put("mask_urls", publicMasks);
        publicResult.put("segmentation", segmentation);

        task.setModelTaskId(result.taskId());
        task.setReferenceId(String.valueOf(result.reference().get("reference_id")));
        task.setSchemaVersion(result.schemaVersion() == null ? 1 : result.schemaVersion());
        task.setModelVersion(result.modelVersion());
        task.setCapabilitiesJson(json(result.capabilities() == null ? Map.of() : result.capabilities()));
        task.setRawResultJson(result.rawJson() == null ? json(result) : result.rawJson());
        task.setResultJson(json(publicResult));
        task.setAssetUrlsJson(json(assetUrls));
        task.setLatencyMs((int) Math.max(0, (System.nanoTime() - started) / 1_000_000));
        if (mapper.markSucceeded(task) == 1) {
            practiceRecordMapper.updateAnalysisStatus(task.getPracticeId(), "succeeded", LocalDateTime.now(clock));
            eventService.publish(task.getUserId(), task.getTaskId());
        }
    }

    private Map<String, String> persistAssets(String taskId, ModelPracticeAnalysisResult result) {
        Map<String, String> modelUrls = new LinkedHashMap<>();
        modelUrls.put("overlay", required(result.overlayUrl(), "overlay"));
        modelUrls.put("alignment-overlay", required(result.alignmentOverlayUrl(), "alignment-overlay"));
        Map<String, Object> segmentation = mutableMap(result.extensions().get("segmentation"));
        Map<String, Object> masks = mutableMap(segmentation.get("mask_urls"));
        for (String mask : MASK_NAMES) {
            modelUrls.put("mask-" + mask, required(stringValue(masks.get(mask)), "mask-" + mask));
        }

        Map<String, String> platformUrls = new LinkedHashMap<>();
        modelUrls.forEach((name, url) -> {
            ModelPracticeAsset asset = modelClient.fetchAsset(url);
            String extension = asset.contentType().startsWith("image/jpeg") ? "jpg" : "png";
            FileUploadVo stored = storage.upload(
                    asset.body(), taskId + "-" + name + "." + extension,
                    extension.equals("jpg") ? "image/jpeg" : "image/png", "analysis");
            platformUrls.put(name, stored.url());
        });
        return platformUrls;
    }

    private void validateIdentity(PracticeEvaluation task, ModelPracticeAnalysisResult result) {
        if (result == null
                || !task.getPracticeId().toString().equals(result.practiceId())
                || result.course() == null
                || !task.getCourseId().equals(stringValue(result.course().get("course_id")))
                || result.reference() == null
                || !task.getTargetChar().equals(stringValue(result.reference().get("target_char")))
                || stringValue(result.reference().get("reference_id")) == null
                || result.modelVersion() == null
                || !"succeeded".equals(result.status())) {
            throw new ResponseMismatchException("模型响应与练习任务不匹配。");
        }
    }

    private void handleFailure(PracticeEvaluation task, String code, String message, boolean retryable) {
        if (retryable && task.getAttemptCount() < task.getMaxAttempts()) {
            long delaySeconds = task.getAttemptCount() <= 1 ? 5 : 15;
            if (mapper.scheduleRetry(task.getId(), code, message, LocalDateTime.now(clock).plusSeconds(delaySeconds)) == 1) {
                practiceRecordMapper.updateAnalysisStatus(task.getPracticeId(), "pending", null);
                eventService.publish(task.getUserId(), task.getTaskId());
            }
        } else {
            if (mapper.markFailed(task.getId(), code, message) == 1) {
                practiceRecordMapper.updateAnalysisStatus(task.getPracticeId(), "failed", LocalDateTime.now(clock));
                eventService.publish(task.getUserId(), task.getTaskId());
            }
        }
    }

    private boolean retryable(ModelApiException exception) {
        return exception.getHttpStatus() == 429 || exception.getHttpStatus() >= 500;
    }

    private String safeMessage(ModelApiException exception) {
        return exception.getMessage() == null || exception.getMessage().isBlank()
                ? "模型服务暂时不可用。" : exception.getMessage();
    }

    private String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ResponseMismatchException("模型响应缺少资源：" + name);
        }
        return value;
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private Map<String, Object> publicResult(ModelPracticeAnalysisResult result) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("task_id", result.taskId());
        value.put("practice_id", result.practiceId());
        value.put("status", result.status());
        value.put("schema_version", result.schemaVersion());
        value.put("model_version", result.modelVersion());
        value.put("course", sanitize(result.course()));
        value.put("reference", sanitize(result.reference()));
        value.put("scores", sanitize(result.scores()));
        value.put("feedback", sanitize(result.feedback()));
        for (String key : List.of("ai_feedback", "score_interpretation")) {
            if (result.extensions().containsKey(key)) {
                value.put(key, sanitize(result.extensions().get(key)));
            }
        }
        value.put("segmentation", sanitize(result.extensions().get("segmentation")));
        return value;
    }

    private Object sanitize(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> clean = new LinkedHashMap<>();
            map.forEach((key, item) -> {
                String name = String.valueOf(key);
                if (!name.toLowerCase().contains("url")) {
                    clean.put(name, sanitize(item));
                }
            });
            return clean;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(this::sanitize).toList();
        }
        return value;
    }

    private Map<String, Object> mutableMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((key, item) -> copy.put(String.valueOf(key), item));
            return copy;
        }
        return new LinkedHashMap<>();
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new ResponseMismatchException("模型响应无法保存。");
        }
    }

    private static final class ResponseMismatchException extends RuntimeException {
        private ResponseMismatchException(String message) { super(message); }
    }
}

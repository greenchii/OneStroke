package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.PracticeEvaluationEventService;
import com.onestroke.onestroke.service.PracticeEvaluationService;
import com.onestroke.onestroke.vo.PracticeEvaluationCreateVo;
import com.onestroke.onestroke.vo.PracticeEvaluationAssetVo;
import com.onestroke.onestroke.vo.PracticeEvaluationVo;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/practice-evaluations")
public class PracticeEvaluationController {

    private final PracticeEvaluationService practiceEvaluationService;
    private final PracticeEvaluationEventService practiceEvaluationEventService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PracticeEvaluationCreateVo>> createEvaluation(
            @RequestPart("image") MultipartFile image,
            @RequestParam("practice_id") String practiceId,
            @RequestParam("target_char") String targetChar,
            @RequestParam(required = false, name = "target_style_id") String targetStyleId,
            @RequestParam(name = "course_id") String courseId,
            @RequestParam(required = false, name = "reference_id") String referenceId,
            @RequestParam(required = false, name = "canvas_width") Integer canvasWidth,
            @RequestParam(required = false, name = "canvas_height") Integer canvasHeight,
            @RequestParam(required = false, name = "strokes_json") String strokesJson) {
        PracticeEvaluationCreateVo data = practiceEvaluationService.createEvaluation(
                SecurityUtils.currentUserId(),
                image,
                practiceId,
                targetChar,
                targetStyleId,
                courseId,
                referenceId,
                canvasWidth,
                canvasHeight,
                strokesJson);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new ApiResponse<>(0, "accepted", data));
    }

    @GetMapping("/{taskId}")
    public ApiResponse<PracticeEvaluationVo> getEvaluation(@PathVariable String taskId) {
        return ApiResponse.ok(practiceEvaluationService.getEvaluation(SecurityUtils.currentUserId(), taskId));
    }

    @GetMapping(value = "/{taskId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamEvaluation(@PathVariable String taskId) {
        SseEmitter emitter = practiceEvaluationEventService.subscribe(SecurityUtils.currentUserId(), taskId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }

    @GetMapping("/{taskId}/assets/{assetName}")
    public ResponseEntity<byte[]> getEvaluationAsset(
            @PathVariable String taskId,
            @PathVariable String assetName) {
        PracticeEvaluationAssetVo asset = practiceEvaluationService.getEvaluationAsset(
                SecurityUtils.currentUserId(),
                taskId,
                assetName);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, asset.contentType())
                .body(asset.body());
    }
}

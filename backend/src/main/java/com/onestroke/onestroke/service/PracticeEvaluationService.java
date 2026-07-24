package com.onestroke.onestroke.service;

import com.onestroke.onestroke.vo.PracticeEvaluationCreateVo;
import com.onestroke.onestroke.vo.PracticeEvaluationVo;
import org.springframework.web.multipart.MultipartFile;

public interface PracticeEvaluationService {
    PracticeEvaluationCreateVo createEvaluation(
            Long userId,
            MultipartFile image,
            String practiceId,
            String targetChar,
            String targetStyleId,
            String referenceId,
            Integer canvasWidth,
            Integer canvasHeight,
            String strokesJson);

    PracticeEvaluationVo getEvaluation(Long userId, String taskId);
}

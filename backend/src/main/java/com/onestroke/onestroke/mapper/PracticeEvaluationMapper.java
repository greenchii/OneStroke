package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.PracticeEvaluation;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;

public interface PracticeEvaluationMapper {
    int insert(PracticeEvaluation evaluation);

    PracticeEvaluation findByTaskIdAndUserId(@Param("taskId") String taskId, @Param("userId") Long userId);

    PracticeEvaluation findByPracticeIdAndUserId(@Param("practiceId") Long practiceId, @Param("userId") Long userId);

    int resetFailedToPending(@Param("id") Long id);

    PracticeEvaluation findNextDue(@Param("now") LocalDateTime now, @Param("staleBefore") LocalDateTime staleBefore);

    int claim(@Param("id") Long id, @Param("now") LocalDateTime now, @Param("staleBefore") LocalDateTime staleBefore);

    PracticeEvaluation findById(@Param("id") Long id);

    int markSucceeded(PracticeEvaluation evaluation);

    int scheduleRetry(
            @Param("id") Long id,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("nextAttemptAt") LocalDateTime nextAttemptAt);

    int markFailed(
            @Param("id") Long id,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage);

    int deleteByPracticeIdAndUserId(@Param("practiceId") Long practiceId, @Param("userId") Long userId);
}

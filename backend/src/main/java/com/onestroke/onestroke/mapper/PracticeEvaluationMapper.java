package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.PracticeEvaluation;
import org.apache.ibatis.annotations.Param;

public interface PracticeEvaluationMapper {
    int insert(PracticeEvaluation evaluation);

    PracticeEvaluation findByTaskIdAndUserId(@Param("taskId") String taskId, @Param("userId") Long userId);

    int deleteByPracticeIdAndUserId(@Param("practiceId") Long practiceId, @Param("userId") Long userId);
}

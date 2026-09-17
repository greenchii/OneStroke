package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.PracticeRecord;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;

public interface PracticeRecordMapper {
    List<PracticeRecord> findByUserId(@Param("userId") Long userId);

    PracticeRecord findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    int insert(PracticeRecord record);

    int update(PracticeRecord record);

    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    int updateAnalysisContext(
            @Param("id") Long id,
            @Param("userId") Long userId,
            @Param("courseId") String courseId,
            @Param("targetChar") String targetChar,
            @Param("targetStyleId") String targetStyleId,
            @Param("imageUrl") String imageUrl);

    int updateAnalysisStatus(
            @Param("id") Long id,
            @Param("status") String status,
            @Param("completedAt") LocalDateTime completedAt);
}

package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.PracticeRecord;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface PracticeRecordMapper {
    List<PracticeRecord> findByUserId(@Param("userId") Long userId);

    PracticeRecord findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    int insert(PracticeRecord record);

    int update(PracticeRecord record);

    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);
}

package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.Work;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface WorkMapper {
    List<Work> findByUserId(@Param("userId") Long userId);

    int insert(Work work);

    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);
}

package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.entity.Checkin;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface CheckinMapper {
    Checkin findByUserIdAndDate(@Param("userId") Long userId, @Param("checkinDate") LocalDate checkinDate);

    List<Checkin> findByUserId(@Param("userId") Long userId);

    int insert(Checkin checkin);

    int countByUserId(@Param("userId") Long userId);
}

package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.entity.CourseReview;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface CourseReviewMapper {
    List<CourseReview> findByCourseId(@Param("courseId") Long courseId);
}

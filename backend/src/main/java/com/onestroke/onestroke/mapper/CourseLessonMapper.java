package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.entity.CourseLesson;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface CourseLessonMapper {
    List<CourseLesson> findByCourseId(@Param("courseId") Long courseId);
}

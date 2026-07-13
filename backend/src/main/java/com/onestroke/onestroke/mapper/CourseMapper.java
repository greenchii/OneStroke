package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.entity.Course;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface CourseMapper {
    List<Course> findCourses(@Param("keyword") String keyword, @Param("style") String style, @Param("age") String age);

    Course findById(@Param("id") Long id);
}

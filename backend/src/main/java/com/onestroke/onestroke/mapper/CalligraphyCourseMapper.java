package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.CalligraphyCourse;
import com.onestroke.onestroke.pojo.CourseCharacter;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface CalligraphyCourseMapper {
    List<CalligraphyCourse> findEnabledCourses();

    CalligraphyCourse findById(@Param("courseId") String courseId);

    CalligraphyCourse findEnabledById(@Param("courseId") String courseId);

    List<CourseCharacter> findCharacters(@Param("courseId") String courseId);

    CourseCharacter findEnabledCharacter(
            @Param("courseId") String courseId,
            @Param("targetChar") String targetChar);

    int markAllDisabled();

    int insertCourse(CalligraphyCourse course);

    int updateCourse(CalligraphyCourse course);

    int deleteCharacters(@Param("courseId") String courseId);

    int insertCharacters(@Param("characters") List<CourseCharacter> characters);
}

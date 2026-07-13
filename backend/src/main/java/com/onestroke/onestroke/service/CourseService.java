package com.onestroke.onestroke.service;

import com.onestroke.onestroke.vo.CourseDetailVo;
import com.onestroke.onestroke.vo.CourseVo;
import com.onestroke.onestroke.vo.LessonVo;
import java.util.List;

public interface CourseService {
    List<CourseVo> listCourses(String keyword, String style, String age);

    CourseDetailVo getCourseDetail(Long id);

    List<LessonVo> listLessons(Long courseId);
}

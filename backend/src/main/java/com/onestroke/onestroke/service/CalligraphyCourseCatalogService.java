package com.onestroke.onestroke.service;

import com.onestroke.onestroke.vo.CalligraphyCourseDetailVo;
import com.onestroke.onestroke.vo.CalligraphyCourseVo;
import java.util.List;

public interface CalligraphyCourseCatalogService {
    boolean synchronizeCatalog();

    List<CalligraphyCourseVo> listEnabledCourses();

    CalligraphyCourseDetailVo getEnabledCourse(String courseId);

    void validatePracticeSelection(String courseId, String targetChar, String targetStyleId);
}

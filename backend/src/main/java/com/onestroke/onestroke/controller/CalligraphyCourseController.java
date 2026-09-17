package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.service.CalligraphyCourseCatalogService;
import com.onestroke.onestroke.vo.CalligraphyCourseDetailVo;
import com.onestroke.onestroke.vo.CalligraphyCourseVo;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/calligraphy/courses")
public class CalligraphyCourseController {

    private final CalligraphyCourseCatalogService catalogService;

    @GetMapping
    public ApiResponse<List<CalligraphyCourseVo>> listCourses() {
        return ApiResponse.ok(catalogService.listEnabledCourses());
    }

    @GetMapping("/{courseId}")
    public ApiResponse<CalligraphyCourseDetailVo> getCourse(@PathVariable String courseId) {
        return ApiResponse.ok(catalogService.getEnabledCourse(courseId));
    }
}

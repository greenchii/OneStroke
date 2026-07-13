package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.service.CourseService;
import com.onestroke.onestroke.vo.CourseDetailVo;
import com.onestroke.onestroke.vo.CourseVo;
import com.onestroke.onestroke.vo.LessonVo;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseService courseService;

    @GetMapping
    public ApiResponse<List<CourseVo>> listCourses(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String style,
            @RequestParam(required = false) String age) {
        return ApiResponse.ok(courseService.listCourses(keyword, style, age));
    }

    @GetMapping("/{id}")
    public ApiResponse<CourseDetailVo> getCourseDetail(@PathVariable Long id) {
        return ApiResponse.ok(courseService.getCourseDetail(id));
    }

    @GetMapping("/{id}/lessons")
    public ApiResponse<List<LessonVo>> listLessons(@PathVariable Long id) {
        return ApiResponse.ok(courseService.listLessons(id));
    }
}

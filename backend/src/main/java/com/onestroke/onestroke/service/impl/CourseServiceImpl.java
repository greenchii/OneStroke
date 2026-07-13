package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.entity.Course;
import com.onestroke.onestroke.entity.CourseLesson;
import com.onestroke.onestroke.entity.CourseReview;
import com.onestroke.onestroke.mapper.CourseLessonMapper;
import com.onestroke.onestroke.mapper.CourseMapper;
import com.onestroke.onestroke.mapper.CourseReviewMapper;
import com.onestroke.onestroke.service.CourseService;
import com.onestroke.onestroke.vo.CourseDetailVo;
import com.onestroke.onestroke.vo.CourseVo;
import com.onestroke.onestroke.vo.LessonVo;
import com.onestroke.onestroke.vo.ReviewVo;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {

    private final CourseMapper courseMapper;
    private final CourseLessonMapper courseLessonMapper;
    private final CourseReviewMapper courseReviewMapper;

    @Override
    @Transactional(readOnly = true)
    public List<CourseVo> listCourses(String keyword, String style, String age) {
        return courseMapper.findCourses(keyword, style, age).stream().map(this::toCourseVo).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDetailVo getCourseDetail(Long id) {
        Course course = courseMapper.findById(id);
        if (course == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Course not found");
        }
        CourseDetailVo vo = new CourseDetailVo();
        fillCourseDetailVo(course, vo);
        vo.setLessons(listLessons(id));
        vo.setReviews(courseReviewMapper.findByCourseId(id).stream().map(this::toReviewVo).toList());
        vo.setBenefits(List.of("专业示范讲解", "互动答疑", "课后练习建议"));
        return vo;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LessonVo> listLessons(Long courseId) {
        return courseLessonMapper.findByCourseId(courseId).stream().map(this::toLessonVo).toList();
    }

    private CourseVo toCourseVo(Course course) {
        CourseVo vo = new CourseVo();
        fillCourseVo(course, vo);
        return vo;
    }

    private void fillCourseVo(Course course, CourseVo vo) {
        vo.setId(course.getId());
        vo.setTitle(course.getTitle());
        vo.setGlyph(course.getGlyph());
        vo.setStyle(course.getStyle());
        vo.setAge(course.getAge());
        vo.setLevel(course.getLevel());
        vo.setLessons(course.getLessons());
        vo.setLearned(course.getLearned());
        vo.setColor(course.getColor());
        vo.setTeacher(course.getTeacher());
        vo.setStudents(course.getStudents());
        vo.setRating(course.getRating());
        vo.setDesc(course.getDescription());
    }

    private void fillCourseDetailVo(Course course, CourseDetailVo vo) {
        vo.setId(course.getId());
        vo.setTitle(course.getTitle());
        vo.setGlyph(course.getGlyph());
        vo.setStyle(course.getStyle());
        vo.setAge(course.getAge());
        vo.setLevel(course.getLevel());
        vo.setLearned(course.getLearned());
        vo.setColor(course.getColor());
        vo.setTeacher(course.getTeacher());
        vo.setStudents(course.getStudents());
        vo.setRating(course.getRating());
        vo.setDesc(course.getDescription());
    }

    private LessonVo toLessonVo(CourseLesson lesson) {
        LessonVo vo = new LessonVo();
        vo.setId(lesson.getId());
        vo.setCourseId(lesson.getCourseId());
        vo.setTitle(lesson.getTitle());
        vo.setDuration(lesson.getDuration());
        vo.setStatus(lesson.getStatus());
        vo.setGlyph(lesson.getGlyph());
        return vo;
    }

    private ReviewVo toReviewVo(CourseReview review) {
        ReviewVo vo = new ReviewVo();
        vo.setName(review.getName());
        vo.setStar(review.getStar());
        vo.setContent(review.getContent());
        return vo;
    }
}

package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.mapper.CalligraphyCourseMapper;
import com.onestroke.onestroke.model.ModelApiException;
import com.onestroke.onestroke.model.ModelCourseCatalogResult;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.pojo.CalligraphyCourse;
import com.onestroke.onestroke.pojo.CourseCharacter;
import com.onestroke.onestroke.service.CalligraphyCourseCatalogService;
import com.onestroke.onestroke.vo.CalligraphyCourseCharacterVo;
import com.onestroke.onestroke.vo.CalligraphyCourseDetailVo;
import com.onestroke.onestroke.vo.CalligraphyCourseVo;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalligraphyCourseCatalogServiceImpl implements CalligraphyCourseCatalogService {

    private static final int SUPPORTED_SCHEMA_VERSION = 1;

    private final CalligraphyCourseMapper courseMapper;
    private final ModelPracticeAnalysisClient modelClient;
    private final PlatformTransactionManager transactionManager;

    @Override
    public boolean synchronizeCatalog() {
        ModelCourseCatalogResult catalog;
        try {
            catalog = modelClient.fetchCourseCatalog();
        } catch (ModelApiException exception) {
            log.warn("Model course catalog refresh failed; keeping the last successful snapshot: {}", exception.getErrorCode());
            return false;
        }
        if (catalog == null) {
            log.warn("Model course catalog refresh returned no body; keeping the last successful snapshot");
            return false;
        }
        validateCatalog(catalog);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> replaceSnapshot(catalog));
        return true;
    }

    @Override
    public List<CalligraphyCourseVo> listEnabledCourses() {
        return courseMapper.findEnabledCourses().stream().map(this::toVo).toList();
    }

    @Override
    public CalligraphyCourseDetailVo getEnabledCourse(String courseId) {
        CalligraphyCourse course = courseMapper.findEnabledById(normalize(courseId));
        if (course == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Calligraphy course not found");
        }
        List<CalligraphyCourseCharacterVo> characters = courseMapper.findCharacters(course.getCourseId()).stream()
                .map(character -> new CalligraphyCourseCharacterVo(
                        character.getTargetChar(),
                        character.getDisplayOrder(),
                        character.getReferenceAssetUrl()))
                .toList();
        return new CalligraphyCourseDetailVo(
                course.getCourseId(),
                course.getDisplayName(),
                course.getStyleId(),
                course.getSourceDataset(),
                course.getSourceLicense(),
                course.getCourseStatus(),
                course.getScoringLabel(),
                course.getSupportedCharacterCount(),
                characters);
    }

    @Override
    public void validatePracticeSelection(String courseId, String targetChar, String targetStyleId) {
        String normalizedCourseId = normalize(courseId);
        String normalizedTargetChar = normalize(targetChar);
        CalligraphyCourse course = courseMapper.findById(normalizedCourseId);
        if (course == null || !Boolean.TRUE.equals(course.getEnabled())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "课程缺失、未知或已禁用，请刷新课程目录。");
        }
        if (courseMapper.findEnabledCharacter(normalizedCourseId, normalizedTargetChar) == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "该课程暂未收录此字。");
        }
    }

    private void replaceSnapshot(ModelCourseCatalogResult catalog) {
        courseMapper.markAllDisabled();
        LocalDateTime syncedAt = LocalDateTime.now();
        for (ModelCourseCatalogResult.Course modelCourse : catalog.courses()) {
            CalligraphyCourse course = toCourse(modelCourse, catalog.schemaVersion(), syncedAt);
            if (courseMapper.findById(course.getCourseId()) == null) {
                courseMapper.insertCourse(course);
            } else {
                courseMapper.updateCourse(course);
            }
            courseMapper.deleteCharacters(course.getCourseId());
            courseMapper.insertCharacters(toCharacters(modelCourse));
        }
    }

    private void validateCatalog(ModelCourseCatalogResult catalog) {
        if (!Integer.valueOf(SUPPORTED_SCHEMA_VERSION).equals(catalog.schemaVersion())) {
            throw invalidCatalog("Unsupported course catalog schema version");
        }
        if (catalog.courses() == null || catalog.courses().isEmpty()) {
            throw invalidCatalog("Course catalog is empty");
        }
        Set<String> courseIds = new HashSet<>();
        for (ModelCourseCatalogResult.Course course : catalog.courses()) {
            requireText(course.courseId(), "Course id is required");
            requireText(course.displayName(), "Course display name is required");
            requireText(course.styleId(), "Course style id is required");
            requireText(course.scoringLabel(), "Course scoring label is required");
            if (!courseIds.add(course.courseId().trim())) {
                throw invalidCatalog("Duplicate course id: " + course.courseId());
            }
            if (course.enabled() == null || course.supportedCharacterCount() == null) {
                throw invalidCatalog("Course status or character count is invalid: " + course.courseId());
            }
            if (Boolean.TRUE.equals(course.enabled()) && !Boolean.TRUE.equals(course.cacheAvailable())) {
                throw invalidCatalog("Enabled course cache is unavailable: " + course.courseId());
            }
            if (course.supportedCharacterCount() != 100
                    || course.characters() == null
                    || course.characters().size() != 100) {
                throw invalidCatalog("Each course must contain exactly 100 characters: " + course.courseId());
            }
            Set<String> targetChars = new HashSet<>();
            for (ModelCourseCatalogResult.CharacterEntry character : course.characters()) {
                requireText(character.targetChar(), "Target char is required");
                requireText(character.referenceId(), "Reference id is required");
                String targetChar = character.targetChar().trim();
                if (targetChar.codePointCount(0, targetChar.length()) != 1) {
                    throw invalidCatalog("Target char must contain one Unicode character");
                }
                if (!targetChars.add(targetChar)) {
                    throw invalidCatalog("Duplicate target char in course: " + targetChar);
                }
            }
        }
    }

    private CalligraphyCourse toCourse(
            ModelCourseCatalogResult.Course source,
            Integer schemaVersion,
            LocalDateTime syncedAt) {
        CalligraphyCourse course = new CalligraphyCourse();
        course.setCourseId(source.courseId().trim());
        course.setDisplayName(source.displayName().trim());
        course.setStyleId(source.styleId().trim());
        course.setSourceDataset(normalize(source.sourceDataset()));
        course.setSourceLicense(normalize(source.sourceLicense()));
        course.setCourseStatus(normalize(source.status()));
        course.setEnabled(source.enabled());
        course.setScoringLabel(source.scoringLabel().trim());
        course.setSchemaVersion(schemaVersion);
        course.setSupportedCharacterCount(source.supportedCharacterCount());
        course.setCacheAvailable(source.cacheAvailable());
        course.setCatalogSyncedAt(syncedAt);
        return course;
    }

    private List<CourseCharacter> toCharacters(ModelCourseCatalogResult.Course source) {
        List<ModelCourseCatalogResult.CharacterEntry> sourceCharacters = source.characters();
        return java.util.stream.IntStream.range(0, sourceCharacters.size())
                .mapToObj(index -> {
                    ModelCourseCatalogResult.CharacterEntry sourceCharacter = sourceCharacters.get(index);
                    CourseCharacter character = new CourseCharacter();
                    character.setCourseId(source.courseId().trim());
                    character.setTargetChar(sourceCharacter.targetChar().trim());
                    character.setReferenceId(sourceCharacter.referenceId().trim());
                    character.setDisplayOrder(index);
                    character.setEnabled(true);
                    character.setReferenceAssetUrl("/references/" + source.courseId().trim() + "/" + sourceCharacter.targetChar().trim() + ".png");
                    return character;
                })
                .toList();
    }

    private CalligraphyCourseVo toVo(CalligraphyCourse course) {
        return new CalligraphyCourseVo(
                course.getCourseId(),
                course.getDisplayName(),
                course.getStyleId(),
                course.getSourceDataset(),
                course.getSourceLicense(),
                course.getCourseStatus(),
                course.getScoringLabel(),
                course.getSupportedCharacterCount());
    }

    private void requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw invalidCatalog(message);
        }
    }

    private String normalize(String value) {
        return value == null ? null : value.trim();
    }

    private IllegalArgumentException invalidCatalog(String message) {
        return new IllegalArgumentException(message);
    }
}

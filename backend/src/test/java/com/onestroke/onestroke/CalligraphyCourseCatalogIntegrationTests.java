package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.model.ModelApiException;
import com.onestroke.onestroke.model.ModelCourseCatalogResult;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.service.CalligraphyCourseCatalogService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CalligraphyCourseCatalogIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CalligraphyCourseCatalogService catalogService;

    @MockitoBean
    private ModelPracticeAnalysisClient modelPracticeAnalysisClient;

    private String token;

    @BeforeEach
    void resetCatalogAndRegisterUser() throws Exception {
        jdbcTemplate.update("delete from course_character");
        jdbcTemplate.update("delete from calligraphy_course");
        token = registerAndGetToken();
    }

    @Test
    void synchronizesAndServesEnabledCourseCatalogSnapshot() throws Exception {
        when(modelPracticeAnalysisClient.fetchCourseCatalog()).thenReturn(catalog(
                course("ouyang_xun_regular_100_beta", "欧阳询楷书·100字练习包（Beta）", true),
                course("wang_xizhi_running_100_beta", "王羲之行书·100字练习包（Beta）", false)));

        assertThat(catalogService.synchronizeCatalog()).isTrue();

        mockMvc.perform(get("/api/calligraphy/courses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].course_id").value("ouyang_xun_regular_100_beta"))
                .andExpect(jsonPath("$.data[0].display_name").value("欧阳询楷书·100字练习包（Beta）"))
                .andExpect(jsonPath("$.data[0].supported_character_count").value(100))
                .andExpect(jsonPath("$.data[0].scoring_label").value("参考结构匹配度"));

        mockMvc.perform(get("/api/calligraphy/courses/{courseId}", "ouyang_xun_regular_100_beta")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.course_id").value("ouyang_xun_regular_100_beta"))
                .andExpect(jsonPath("$.data.characters.length()").value(100))
                .andExpect(jsonPath("$.data.characters[0].target_char").value("永"))
                .andExpect(jsonPath("$.data.characters[0].reference_id").doesNotExist());
    }

    @Test
    void keepsLastSuccessfulSnapshotWhenModelIsUnavailable() throws Exception {
        when(modelPracticeAnalysisClient.fetchCourseCatalog()).thenReturn(catalog(
                course("ouyang_xun_regular_100_beta", "欧阳询楷书·100字练习包（Beta）", true)));
        assertThat(catalogService.synchronizeCatalog()).isTrue();
        when(modelPracticeAnalysisClient.fetchCourseCatalog())
                .thenThrow(new ModelApiException(503, "MODEL_API_UNAVAILABLE", "Model API is unavailable"));

        assertThat(catalogService.synchronizeCatalog()).isFalse();

        mockMvc.perform(get("/api/calligraphy/courses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].course_id").value("ouyang_xun_regular_100_beta"));
    }

    @Test
    void disablesCatalogCoursesMissingFromTheNextSnapshotWithoutDeletingThem() {
        when(modelPracticeAnalysisClient.fetchCourseCatalog()).thenReturn(catalog(
                course("ouyang_xun_regular_100_beta", "欧阳询楷书·100字练习包（Beta）", true),
                course("wang_xizhi_running_100_beta", "王羲之行书·100字练习包（Beta）", true)));
        assertThat(catalogService.synchronizeCatalog()).isTrue();
        when(modelPracticeAnalysisClient.fetchCourseCatalog()).thenReturn(catalog(
                course("ouyang_xun_regular_100_beta", "欧阳询楷书·100字练习包（Beta）", true)));

        assertThat(catalogService.synchronizeCatalog()).isTrue();

        Boolean enabled = jdbcTemplate.queryForObject(
                "select enabled from calligraphy_course where course_id = ?",
                Boolean.class,
                "wang_xizhi_running_100_beta");
        Integer characters = jdbcTemplate.queryForObject(
                "select count(*) from course_character where course_id = ?",
                Integer.class,
                "wang_xizhi_running_100_beta");
        assertThat(enabled).isFalse();
        assertThat(characters).isEqualTo(100);
    }

    @Test
    void rejectsDuplicateCourseCharacterKeysAtTheDatabaseBoundary() {
        when(modelPracticeAnalysisClient.fetchCourseCatalog()).thenReturn(catalog(
                course("ouyang_xun_regular_100_beta", "欧阳询楷书·100字练习包（Beta）", true)));
        assertThat(catalogService.synchronizeCatalog()).isTrue();

        assertThatThrownBy(() -> jdbcTemplate.update("""
                        insert into course_character (
                            course_id, target_char, reference_id, display_order, enabled
                        ) values (?, ?, ?, ?, ?)
                        """,
                "ouyang_xun_regular_100_beta", "永", "duplicate-reference", 101, true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsInvalidCatalogBeforeChangingTheLastSuccessfulSnapshot() {
        when(modelPracticeAnalysisClient.fetchCourseCatalog()).thenReturn(catalog(
                course("ouyang_xun_regular_100_beta", "原课程名称", true)));
        assertThat(catalogService.synchronizeCatalog()).isTrue();
        ModelCourseCatalogResult.Course invalidCourse = new ModelCourseCatalogResult.Course(
                "ouyang_xun_regular_100_beta",
                "不应写入的新名称",
                "ouyang_xun_regular_calli_tongji_beta",
                "Calli-Tongji Beta",
                "CC-BY-NC-4.0",
                "beta_reference_pack",
                true,
                "参考结构匹配度",
                99,
                true,
                characters().subList(0, 99));
        when(modelPracticeAnalysisClient.fetchCourseCatalog()).thenReturn(catalog(invalidCourse));

        assertThatThrownBy(catalogService::synchronizeCatalog)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 100 characters");

        String displayName = jdbcTemplate.queryForObject(
                "select display_name from calligraphy_course where course_id = ?",
                String.class,
                "ouyang_xun_regular_100_beta");
        assertThat(displayName).isEqualTo("原课程名称");
    }

    private ModelCourseCatalogResult catalog(ModelCourseCatalogResult.Course... courses) {
        return new ModelCourseCatalogResult(1, List.of(courses));
    }

    private ModelCourseCatalogResult.Course course(String courseId, String displayName, boolean enabled) {
        return new ModelCourseCatalogResult.Course(
                courseId,
                displayName,
                courseId.startsWith("ouyang")
                        ? "ouyang_xun_regular_calli_tongji_beta"
                        : "wang_xizhi_running_calli_tongji_beta",
                "Calli-Tongji Beta",
                "CC-BY-NC-4.0",
                "beta_reference_pack",
                enabled,
                "参考结构匹配度",
                100,
                true,
                characters());
    }

    private List<ModelCourseCatalogResult.CharacterEntry> characters() {
        List<ModelCourseCatalogResult.CharacterEntry> characters = new ArrayList<>();
        characters.add(new ModelCourseCatalogResult.CharacterEntry("永", "reference-yong"));
        for (int index = 0; index < 99; index++) {
            String targetChar = new String(Character.toChars(0x4E00 + index));
            characters.add(new ModelCourseCatalogResult.CharacterEntry(targetChar, "reference-" + index));
        }
        return characters;
    }

    private String registerAndGetToken() throws Exception {
        String account = "catalog-" + UUID.randomUUID();
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456","name":"课程目录测试"}
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/token").asText();
    }
}

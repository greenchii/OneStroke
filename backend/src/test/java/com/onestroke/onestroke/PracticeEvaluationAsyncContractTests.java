package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PracticeEvaluationAsyncContractTests {

    private static final byte[] VALID_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p9sAAAAASUVORK5CYII=");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockitoBean private ObjectStorageGateway objectStorageGateway;
    @MockitoBean private ModelPracticeAnalysisClient modelPracticeAnalysisClient;

    private String token;
    private Long practiceId;

    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("delete from practice_evaluations");
        jdbcTemplate.update("delete from course_character");
        jdbcTemplate.update("delete from calligraphy_course");
        jdbcTemplate.update("""
                insert into calligraphy_course (
                    course_id, display_name, style_id, course_status, enabled, scoring_label,
                    schema_version, supported_character_count, cache_available, catalog_synced_at
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp)
                """, "ouyang_xun_regular_100_beta", "欧阳询楷书", "ouyang_style", "active",
                true, "参考结构匹配度", 1, 100, true);
        jdbcTemplate.update("""
                insert into course_character (course_id, target_char, reference_id, display_order, enabled)
                values (?, ?, ?, ?, ?)
                """, "ouyang_xun_regular_100_beta", "永", "ref-yong", 0, true);
        token = register();
        practiceId = createPracticeRecord();
    }

    @Test
    void enqueuesCoursePracticeWithoutStyleOrCanvasAndDoesNotBlockOnModel() throws Exception {
        MvcResult result = submit(false)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andReturn();

        String taskId = objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/data/task_id").asText();
        assertThat(taskId).startsWith("eval_");
        assertThat(jdbcTemplate.queryForObject(
                "select course_id from practice_evaluations where task_id = ?", String.class, taskId))
                .isEqualTo("ouyang_xun_regular_100_beta");
        assertThat(jdbcTemplate.queryForObject(
                "select image_url from practice_evaluations where task_id = ?", String.class, taskId))
                .startsWith("/uploads/practice/");
        verify(modelPracticeAnalysisClient, never()).analyze(any(), anyString(), anyString(), anyString());
    }

    @Test
    void rejectsBrowserSuppliedReferenceId() throws Exception {
        mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(image())
                        .param("practice_id", practiceId.toString())
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("target_char", "永")
                        .param("reference_id", "browser-controlled")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("reference_id must not be supplied by the client"));
    }

    @Test
    void returnsSameTaskForRepeatedPracticeSubmission() throws Exception {
        String first = objectMapper.readTree(submit(false).andReturn().getResponse().getContentAsString())
                .at("/data/task_id").asText();
        String second = objectMapper.readTree(submit(false).andReturn().getResponse().getContentAsString())
                .at("/data/task_id").asText();

        assertThat(second).isEqualTo(first);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from practice_evaluations where practice_id = ?", Integer.class, practiceId))
                .isEqualTo(1);
    }

    @Test
    void resubmittingFailedPracticeResetsSameTaskToPending() throws Exception {
        String taskId = objectMapper.readTree(submit(false).andReturn().getResponse().getContentAsString())
                .at("/data/task_id").asText();
        jdbcTemplate.update("""
                update practice_evaluations
                set status = 'failed', attempt_count = 3, error_code = 'MODEL_API_TIMEOUT'
                where task_id = ?
                """, taskId);
        jdbcTemplate.update("update practice_records set analysis_status = 'failed' where id = ?", practiceId);

        submit(false)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.task_id").value(taskId))
                .andExpect(jsonPath("$.data.status").value("pending"));

        assertThat(jdbcTemplate.queryForObject(
                "select attempt_count from practice_evaluations where task_id = ?", Integer.class, taskId))
                .isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select analysis_status from practice_records where id = ?", String.class, practiceId))
                .isEqualTo("pending");
    }

    private org.springframework.test.web.servlet.ResultActions submit(boolean includeReferenceId) throws Exception {
        var request = multipart("/api/v1/practice-evaluations")
                .file(image())
                .param("practice_id", practiceId.toString())
                .param("course_id", "ouyang_xun_regular_100_beta")
                .param("target_char", "永")
                .header("Authorization", "Bearer " + token);
        if (includeReferenceId) {
            request.param("reference_id", "browser-controlled");
        }
        return mockMvc.perform(request);
    }

    private MockMultipartFile image() {
        return new MockMultipartFile("image", "practice.png", "image/png", VALID_PNG);
    }

    private String register() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"async-%s","password":"123456","name":"异步分析测试"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/token").asText();
    }

    private Long createPracticeRecord() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/practice/records")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"永字练习","image":"/uploads/practice/original.png"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/id").asLong();
    }
}

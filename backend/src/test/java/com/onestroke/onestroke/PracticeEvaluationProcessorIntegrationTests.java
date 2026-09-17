package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.model.ModelApiException;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.model.ModelPracticeAnalysisResult;
import com.onestroke.onestroke.model.ModelPracticeAsset;
import com.onestroke.onestroke.service.impl.PracticeEvaluationProcessor;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import java.io.InputStream;
import java.util.Base64;
import java.util.List;
import java.util.Map;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PracticeEvaluationProcessorIntegrationTests {

    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p9sAAAAASUVORK5CYII=");
    private static final List<String> MASKS = List.of("vec1", "vec2", "vec3", "vec4", "vec5", "keypoint");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PracticeEvaluationProcessor processor;

    @MockitoBean private ObjectStorageGateway objectStorageGateway;
    @MockitoBean private ModelPracticeAnalysisClient modelClient;

    private String token;
    private Long practiceId;

    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("delete from practice_evaluations");
        seedCourse();
        token = register();
        practiceId = createPracticeRecord();
        when(objectStorageGateway.get(anyString())).thenReturn(PNG);
        when(modelClient.fetchAsset(anyString())).thenReturn(new ModelPracticeAsset(PNG, "image/png"));
    }

    @Test
    void completesTaskAndPersistsAllPlatformAssetsAndRawResult() throws Exception {
        String taskId = enqueue();
        Map<String, String> maskUrls = MASKS.stream().collect(java.util.stream.Collectors.toMap(
                name -> name, name -> "https://model.example.com/artifacts/" + name + ".png"));
        String exactRawJson = "{ \"exact\" : true, \"overlay_url\" : \"https://model.example.com/raw.png\" }";
        when(modelClient.analyze(any(), anyString(), anyString(), anyString()))
                .thenReturn(result(practiceId.toString(), "ouyang_xun_regular_100_beta", "永", maskUrls)
                        .withRawJson(exactRawJson));

        assertThat(processor.processNext()).isTrue();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select * from practice_evaluations where task_id = ?", taskId);
        assertThat(row.get("status")).isEqualTo("succeeded");
        assertThat(row.get("reference_id")).isEqualTo("ref-yong-model");
        assertThat(row.get("model_version")).isEqualTo("segformer-b2-v1");
        assertThat(row.get("model_task_id")).isEqualTo("model-task-1");
        String raw = String.valueOf(row.get("raw_result_json"));
        assertThat(raw).isEqualTo(exactRawJson);
        String publicResult = String.valueOf(row.get("result_json"));
        String assets = String.valueOf(row.get("asset_urls_json"));
        assertThat(publicResult).doesNotContain("model.example.com");
        assertThat(assets).doesNotContain("model.example.com");
        assertThat(assets).contains("mask-vec1", "mask-vec2", "mask-vec3", "mask-vec4", "mask-vec5", "mask-keypoint");
    }

    @Test
    void schedulesRetryForTransientModelFailure() throws Exception {
        String taskId = enqueue();
        when(modelClient.analyze(any(), anyString(), anyString(), anyString()))
                .thenThrow(new ModelApiException(503, "MODEL_API_TIMEOUT", "timed out"));

        processor.processNext();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select status, attempt_count, error_code, next_attempt_at from practice_evaluations where task_id = ?",
                taskId);
        assertThat(row.get("status")).isEqualTo("pending");
        assertThat(row.get("attempt_count")).isEqualTo(1);
        assertThat(row.get("error_code")).isEqualTo("MODEL_API_TIMEOUT");
        assertThat(row.get("next_attempt_at")).isNotNull();

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.attempt_count").value(1))
                .andExpect(jsonPath("$.data.max_attempts").value(3))
                .andExpect(jsonPath("$.data.next_attempt_at").isNotEmpty());
    }

    @Test
    void failsWithoutRetryWhenModelResponseIdentityDoesNotMatch() throws Exception {
        String taskId = enqueue();
        when(modelClient.analyze(any(), anyString(), anyString(), anyString()))
                .thenReturn(result("different-practice", "ouyang_xun_regular_100_beta", "永", Map.of()));

        processor.processNext();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select status, error_code from practice_evaluations where task_id = ?", taskId);
        assertThat(row.get("status")).isEqualTo("failed");
        assertThat(row.get("error_code")).isEqualTo("MODEL_RESPONSE_MISMATCH");
        assertThat(jdbcTemplate.queryForObject(
                "select image_url from practice_evaluations where task_id = ?", String.class, taskId))
                .startsWith("/uploads/practice/");
    }

    @Test
    void failsWithoutRetryWhenModelTargetCharacterDoesNotMatch() throws Exception {
        String taskId = enqueue();
        when(modelClient.analyze(any(), anyString(), anyString(), anyString()))
                .thenReturn(result(practiceId.toString(), "ouyang_xun_regular_100_beta", "天", Map.of()));

        processor.processNext();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select status, attempt_count, error_code, next_attempt_at from practice_evaluations where task_id = ?",
                taskId);
        assertThat(row.get("status")).isEqualTo("failed");
        assertThat(row.get("attempt_count")).isEqualTo(1);
        assertThat(row.get("error_code")).isEqualTo("MODEL_RESPONSE_MISMATCH");
        assertThat(row.get("next_attempt_at")).isNull();
    }

    @Test
    void stopsAfterThreeTransientAttemptsAndKeepsOriginalPractice() throws Exception {
        String taskId = enqueue();
        when(modelClient.analyze(any(), anyString(), anyString(), anyString()))
                .thenThrow(new ModelApiException(503, "MODEL_API_UNAVAILABLE", "offline"));

        processor.processNext();
        jdbcTemplate.update("update practice_evaluations set next_attempt_at = timestamp '2000-01-01 00:00:00' where task_id = ?", taskId);
        processor.processNext();
        jdbcTemplate.update("update practice_evaluations set next_attempt_at = timestamp '2000-01-01 00:00:00' where task_id = ?", taskId);
        processor.processNext();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select status, attempt_count, image_url from practice_evaluations where task_id = ?", taskId);
        assertThat(row.get("status")).isEqualTo("failed");
        assertThat(row.get("attempt_count")).isEqualTo(3);
        assertThat(row.get("image_url")).asString().startsWith("/uploads/practice/");
        assertThat(jdbcTemplate.queryForObject(
                "select analysis_status from practice_records where id = ?", String.class, practiceId))
                .isEqualTo("failed");

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.attempt_count").value(3))
                .andExpect(jsonPath("$.data.max_attempts").value(3))
                .andExpect(jsonPath("$.data.next_attempt_at").doesNotExist());
    }

    private ModelPracticeAnalysisResult result(
            String responsePracticeId, String courseId, String targetChar, Map<String, String> maskUrls) {
        return new ModelPracticeAnalysisResult(
                "model-task-1", responsePracticeId, "succeeded", 1, "segformer-b2-v1",
                Map.of("course_id", courseId),
                Map.of("reference_id", "ref-yong-model", "target_char", targetChar),
                Map.of("prototype_structure_score", 82.0),
                List.of(Map.of("message", "ok")), Map.of("segmentation", true),
                "https://model.example.com/artifacts/overlay.png",
                "https://model.example.com/artifacts/alignment.png",
                Map.of(
                        "segmentation", Map.of("mask_urls", maskUrls),
                        "debug_url", "https://model.example.com/private-debug.json"));
    }

    private String enqueue() throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", PNG))
                        .param("practice_id", practiceId.toString())
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("target_char", "永")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/task_id").asText();
    }

    private void seedCourse() {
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
    }

    private String register() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"processor-%s","password":"123456","name":"处理器测试"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/token").asText();
    }

    private Long createPracticeRecord() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/practice/records")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"永字练习\",\"image\":\"/uploads/practice/original.png\"}"))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/id").asLong();
    }
}

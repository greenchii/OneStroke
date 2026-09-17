package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.model.ModelPracticeAnalysisResult;
import com.onestroke.onestroke.security.JwtService;
import com.onestroke.onestroke.service.PracticeEvaluationEventService;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.hamcrest.Matchers.startsWith;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PracticeEvaluationIntegrationTests {

    private static final byte[] VALID_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p9sAAAAASUVORK5CYII=");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PracticeEvaluationEventService eventService;

    @MockitoBean
    private ObjectStorageGateway objectStorageGateway;

    @MockitoBean
    private ModelPracticeAnalysisClient modelPracticeAnalysisClient;

    private String token;
    private Long practiceId;

    @BeforeEach
    void registerUserAndPracticeRecord() throws Exception {
        seedEnabledCourseCatalog();
        token = registerAndGetToken("evaluation");
        practiceId = createPracticeRecord(token);
        when(modelPracticeAnalysisClient.analyze(any(), anyString(), anyString(), anyString()))
                .thenAnswer(invocation -> new ModelPracticeAnalysisResult(
                        "eval_model_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                        invocation.getArgument(1),
                        "succeeded",
                        1,
                        "segformer-b2-v1",
                        Map.of("course_id", invocation.getArgument(2), "display_name", "欧阳询楷书·100字练习包（Beta）"),
                        Map.of("reference_id", "ref_yong_001", "target_char", invocation.getArgument(3)),
                        Map.of("prototype_structure_score", 82.0),
                        List.of(Map.of("type", "structure", "message", "整体重心略偏右")),
                        Map.of("segmentation", true, "style_scoring", true, "natural_language_feedback", true, "stroke_order_analysis", false),
                        "https://model.example.com/artifacts/overlay.png",
                        "https://model.example.com/artifacts/alignment_overlay.png",
                        Map.of()));
    }

    @Test
    void createsPracticeEvaluationTaskForOwnedPracticeRecord() throws Exception {
        mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", VALID_PNG))
                        .param("practice_id", practiceId.toString())
                        .param("target_char", "永")
                        .param("target_style_id", "ouyang_xun_regular_calli_tongji_beta")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .param("strokes_json", "{\"strokes\":[]}")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("accepted"))
                .andExpect(jsonPath("$.data.task_id").value(startsWith("eval_")))
                .andExpect(jsonPath("$.data.practice_id").value(practiceId.toString()))
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andExpect(jsonPath("$.data.poll_after_ms").value(1000));
    }

    @Test
    void returnsPracticeEvaluationResultForCurrentUser() throws Exception {
        String taskId = createEvaluationTask(token, practiceId);

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.task_id").value(taskId))
                .andExpect(jsonPath("$.data.practice_id").value(practiceId.toString()))
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andExpect(jsonPath("$.data.schema_version").value(1))
                .andExpect(jsonPath("$.data.course_id").value("ouyang_xun_regular_100_beta"))
                .andExpect(jsonPath("$.data.target_char").value("永"))
                .andExpect(jsonPath("$.data.target_style_id").value("ouyang_xun_regular_calli_tongji_beta"));
    }

    @Test
    void rejectsPracticeEvaluationLookupForAnotherUser() throws Exception {
        String taskId = createEvaluationTask(token, practiceId);
        String anotherToken = registerAndGetToken("evaluation-other");

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}", taskId)
                        .header("Authorization", "Bearer " + anotherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void rejectsInvalidPracticeEvaluationImageBeforeCreatingTask() throws Exception {
        mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", new byte[]{1, 2, 3}))
                        .param("practice_id", practiceId.toString())
                        .param("target_char", "永")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("target_style_id", "zhao_mengfu_kaishu")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("图片为空、损坏或格式不支持，请重新书写。"));
    }

    @Test
    void rejectsNewEvaluationWhenCourseIsDisabled() throws Exception {
        jdbcTemplate.update(
                "update calligraphy_course set enabled = false where course_id = ?",
                "ouyang_xun_regular_100_beta");

        mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", VALID_PNG))
                        .param("practice_id", practiceId.toString())
                        .param("target_char", "永")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("target_style_id", "ouyang_xun_regular_calli_tongji_beta")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("课程缺失、未知或已禁用，请刷新课程目录。"));

        verify(modelPracticeAnalysisClient, never()).analyze(any(), anyString(), anyString(), anyString());
    }

    @Test
    void rejectsCharacterThatIsNotInTheSelectedCourse() throws Exception {
        mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", VALID_PNG))
                        .param("practice_id", practiceId.toString())
                        .param("target_char", "亮")
                        .param("target_style_id", "ouyang_xun_regular_calli_tongji_beta")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该课程暂未收录此字。"));

        verify(modelPracticeAnalysisClient, never()).analyze(any(), anyString(), anyString(), anyString());
    }

    @Test
    void keepsHistoricalEvaluationReadableAfterCourseIsDisabled() throws Exception {
        String taskId = createEvaluationTask(token, practiceId);
        jdbcTemplate.update(
                "update calligraphy_course set enabled = false where course_id = ?",
                "ouyang_xun_regular_100_beta");

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task_id").value(taskId))
                .andExpect(jsonPath("$.data.status").value("pending"));
    }

    @Test
    void ignoresOptionalStyleMismatchInCourseMode() throws Exception {
        mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", VALID_PNG))
                        .param("practice_id", practiceId.toString())
                        .param("target_char", "永")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("target_style_id", "zhao_mengfu_kaishu")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("pending"));
    }

    @Test
    void streamsAlreadyCompletedEvaluationAndClosesConnection() throws Exception {
        String taskId = createEvaluationTask(token, practiceId);
        jdbcTemplate.update("""
                update practice_evaluations
                set status = 'succeeded', result_json = '{"scores":{"prototype_structure_score":82}}',
                    capabilities_json = '{"style_scoring":true}', completed_at = current_timestamp
                where task_id = ?
                """, taskId);

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}/events", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(request().asyncStarted())
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-cache")))
                .andExpect(header().string("X-Accel-Buffering", "no"))
                .andExpect(content().string(containsString("event:completed")))
                .andExpect(content().string(containsString(taskId)));
    }

    @Test
    void rejectsUnauthenticatedEvaluationEventStream() throws Exception {
        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}/events", "eval_missing"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void hidesEvaluationEventStreamFromAnotherUser() throws Exception {
        String taskId = createEvaluationTask(token, practiceId);
        String anotherToken = registerAndGetToken("evaluation-stream-other");

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}/events", taskId)
                        .header("Authorization", "Bearer " + anotherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void streamsFailureThatOccursAfterSubscription() throws Exception {
        String taskId = createEvaluationTask(token, practiceId);
        MvcResult stream = mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}/events", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(request().asyncStarted())
                .andExpect(content().string(containsString("event:status")))
                .andReturn();

        jdbcTemplate.update("""
                update practice_evaluations
                set status = 'failed', error_code = 'MODEL_INFERENCE_FAILED',
                    error_message = '模型推理失败', completed_at = current_timestamp
                where task_id = ?
                """, taskId);
        eventService.publish(jwtService.parseUserId(token), taskId);

        String body = stream.getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(body)
                .contains("event:failed")
                .contains("MODEL_INFERENCE_FAILED")
                .contains(taskId);
    }

    @Test
    void streamsCompletionThatOccursAfterSubscription() throws Exception {
        String taskId = createEvaluationTask(token, practiceId);
        MvcResult stream = mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}/events", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(request().asyncStarted())
                .andExpect(content().string(containsString("event:status")))
                .andReturn();

        jdbcTemplate.update("""
                update practice_evaluations
                set status = 'succeeded', result_json = '{"scores":{"prototype_structure_score":88}}',
                    capabilities_json = '{"style_scoring":true}', completed_at = current_timestamp
                where task_id = ?
                """, taskId);
        eventService.publish(jwtService.parseUserId(token), taskId);

        String body = stream.getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(body)
                .contains("event:completed")
                .contains("prototype_structure_score")
                .contains(taskId);
    }

    private String registerAndGetToken(String prefix) throws Exception {
        String account = prefix + "-" + UUID.randomUUID();
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456","name":"AI分析测试"}
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/token").asText();
    }

    private Long createPracticeRecord(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/practice/records")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"永字练习","image":"/uploads/practice/test.png"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/id").asLong();
    }

    private String createEvaluationTask(String token, Long practiceId) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", VALID_PNG))
                        .param("practice_id", practiceId.toString())
                        .param("target_char", "永")
                        .param("target_style_id", "ouyang_xun_regular_calli_tongji_beta")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/task_id").asText();
    }

    private void seedEnabledCourseCatalog() {
        jdbcTemplate.update("delete from course_character");
        jdbcTemplate.update("delete from calligraphy_course");
        jdbcTemplate.update("""
                insert into calligraphy_course (
                    course_id, display_name, style_id, source_dataset, source_license,
                    course_status, enabled, scoring_label, schema_version,
                    supported_character_count, cache_available, catalog_synced_at
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp)
                """,
                "ouyang_xun_regular_100_beta",
                "欧阳询楷书·100字练习包（Beta）",
                "ouyang_xun_regular_calli_tongji_beta",
                "Calli-Tongji Beta",
                "CC-BY-NC-4.0",
                "beta_reference_pack",
                true,
                "参考结构匹配度",
                1,
                1,
                true);
        jdbcTemplate.update("""
                insert into course_character (
                    course_id, target_char, reference_id, display_order, enabled
                ) values (?, ?, ?, ?, ?)
                """,
                "ouyang_xun_regular_100_beta", "永", "ref_yong_001", 0, true);
    }
}

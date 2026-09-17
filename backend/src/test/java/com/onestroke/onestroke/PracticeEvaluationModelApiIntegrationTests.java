package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.model.ModelPracticeAsset;
import com.onestroke.onestroke.model.ModelPracticeAnalysisResult;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import com.onestroke.onestroke.service.impl.PracticeEvaluationProcessor;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PracticeEvaluationModelApiIntegrationTests {

    private static final byte[] VALID_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p9sAAAAASUVORK5CYII=");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PracticeEvaluationProcessor processor;

    @MockitoBean
    private ObjectStorageGateway objectStorageGateway;

    @MockitoBean
    private ModelPracticeAnalysisClient modelPracticeAnalysisClient;

    private String token;
    private Long practiceId;

    @BeforeEach
    void registerUserAndPracticeRecord() throws Exception {
        jdbcTemplate.update("delete from practice_evaluations");
        seedEnabledCourseCatalog();
        token = registerAndGetToken();
        practiceId = createPracticeRecord();
        when(objectStorageGateway.get(anyString())).thenReturn(VALID_PNG);
        when(modelPracticeAnalysisClient.fetchAsset(anyString()))
                .thenReturn(new ModelPracticeAsset(new byte[]{1, 2, 3}, "image/png"));
    }

    @Test
    void storesPracticeEvaluationFromModelApiResponse() throws Exception {
        when(modelPracticeAnalysisClient.analyze(any(), eq(practiceId.toString()), eq("ouyang_xun_regular_100_beta"), eq("永")))
                .thenReturn(new ModelPracticeAnalysisResult(
                        "eval_model_001",
                        practiceId.toString(),
                        "succeeded",
                        1,
                        "segformer-b2-v1",
                        Map.of("course_id", "ouyang_xun_regular_100_beta", "display_name", "欧阳询楷书·100字练习包（Beta）"),
                        Map.of("reference_id", "ref_yong_001", "target_char", "永"),
                        Map.of("prototype_structure_score", 82.0),
                        List.of(Map.of("type", "structure", "severity", "medium", "message", "整体重心略偏右")),
                        Map.of("segmentation", true, "style_scoring", true, "stroke_order_analysis", false),
                        "https://model.example.com/artifacts/eval_model_001/overlay.png",
                        "https://model.example.com/artifacts/eval_model_001/alignment_overlay.png",
                        Map.of("segmentation", Map.of("mask_urls", maskUrls("eval_model_001")))));

        MvcResult createResult = mockMvc.perform(multipart("/api/v1/practice-evaluations")
                        .file(new MockMultipartFile("image", "practice.png", "image/png", VALID_PNG))
                        .param("practice_id", practiceId.toString())
                        .param("target_char", "永")
                        .param("target_style_id", "ouyang_xun_regular_calli_tongji_beta")
                        .param("course_id", "ouyang_xun_regular_100_beta")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andReturn();

        String taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).at("/data/task_id").asText();
        processor.processNext();

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.model_version").value("segformer-b2-v1"))
                .andExpect(jsonPath("$.data.result.scores.prototype_structure_score").value(82.0))
                .andExpect(jsonPath("$.data.result.feedback[0].message").value("整体重心略偏右"))
                .andExpect(jsonPath("$.data.result.overlay_url").value(org.hamcrest.Matchers.startsWith("/uploads/analysis/")))
                .andExpect(jsonPath("$.data.result.alignment_overlay_url").value(org.hamcrest.Matchers.startsWith("/uploads/analysis/")))
                .andExpect(jsonPath("$.data.capabilities.stroke_order_analysis").value(false));

        verify(modelPracticeAnalysisClient).analyze(any(), eq(practiceId.toString()), eq("ouyang_xun_regular_100_beta"), eq("永"));
    }

    @Test
    void proxiesModelEvaluationAssetWithModelApiKey() throws Exception {
        when(modelPracticeAnalysisClient.analyze(any(), eq(practiceId.toString()), eq("ouyang_xun_regular_100_beta"), eq("永")))
                .thenReturn(new ModelPracticeAnalysisResult(
                        "eval_model_002",
                        practiceId.toString(),
                        "succeeded",
                        1,
                        "segformer-b2-v1",
                        Map.of("course_id", "ouyang_xun_regular_100_beta", "display_name", "欧阳询楷书·100字练习包（Beta）"),
                        Map.of("reference_id", "ref_yong_001", "target_char", "永"),
                        Map.of("prototype_structure_score", 82.0),
                        List.of(),
                        Map.of("segmentation", true),
                        "https://model.example.com/artifacts/eval_model_002/overlay.png",
                        "https://model.example.com/artifacts/eval_model_002/alignment_overlay.png",
                        Map.of("segmentation", Map.of("mask_urls", maskUrls("eval_model_002")))));

        MvcResult createResult = mockMvc.perform(multipart("/api/v1/practice-evaluations")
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
        String taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).at("/data/task_id").asText();
        processor.processNext();
        when(objectStorageGateway.get(anyString())).thenReturn(new byte[]{1, 2, 3});

        mockMvc.perform(get("/api/v1/practice-evaluations/{taskId}/assets/overlay", taskId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getResponse().getContentAsByteArray())
                        .containsExactly(1, 2, 3));

        verify(modelPracticeAnalysisClient).fetchAsset("https://model.example.com/artifacts/eval_model_002/overlay.png");
    }

    private Map<String, String> maskUrls(String taskId) {
        return java.util.stream.Stream.of("vec1", "vec2", "vec3", "vec4", "vec5", "keypoint")
                .collect(java.util.stream.Collectors.toMap(
                        name -> name,
                        name -> "https://model.example.com/artifacts/" + taskId + "/" + name + ".png"));
    }

    private String registerAndGetToken() throws Exception {
        String account = "model-api-" + UUID.randomUUID();
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456","name":"模型联调测试"}
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/token").asText();
    }

    private Long createPracticeRecord() throws Exception {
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

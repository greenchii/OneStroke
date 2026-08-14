package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.model.ModelPracticeAnalysisClient;
import com.onestroke.onestroke.model.ModelPracticeAnalysisResult;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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

    @MockitoBean
    private ObjectStorageGateway objectStorageGateway;

    @MockitoBean
    private ModelPracticeAnalysisClient modelPracticeAnalysisClient;

    private String token;
    private Long practiceId;

    @BeforeEach
    void registerUserAndPracticeRecord() throws Exception {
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
                        .param("target_style_id", "zhao_mengfu_kaishu")
                        .param("reference_id", "ref_yong_001")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .param("strokes_json", "{\"strokes\":[]}")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("accepted"))
                .andExpect(jsonPath("$.data.task_id").value(startsWith("eval_model_")))
                .andExpect(jsonPath("$.data.practice_id").value(practiceId.toString()))
                .andExpect(jsonPath("$.data.status").value("succeeded"))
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
                .andExpect(jsonPath("$.data.status").value("succeeded"))
                .andExpect(jsonPath("$.data.schema_version").value(1))
                .andExpect(jsonPath("$.data.model_version").value("segformer-b2-v1"))
                .andExpect(jsonPath("$.data.target_char").value("永"))
                .andExpect(jsonPath("$.data.target_style_id").value("zhao_mengfu_kaishu"))
                .andExpect(jsonPath("$.data.capabilities.segmentation").value(true))
                .andExpect(jsonPath("$.data.capabilities.style_scoring").value(true))
                .andExpect(jsonPath("$.data.result.scores.prototype_structure_score").value(82.0))
                .andExpect(jsonPath("$.data.result.overlay_url").value("/api/v1/practice-evaluations/" + taskId + "/assets/overlay"))
                .andExpect(jsonPath("$.data.result.alignment_overlay_url").value("/api/v1/practice-evaluations/" + taskId + "/assets/alignment-overlay"))
                .andExpect(jsonPath("$.data.result.feedback[0].message").value("整体重心略偏右"));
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
                        .param("target_style_id", "zhao_mengfu_kaishu")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("图片为空、损坏或格式不支持，请重新书写。"));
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
                        .param("target_style_id", "zhao_mengfu_kaishu")
                        .param("reference_id", "ref_yong_001")
                        .param("canvas_width", "1024")
                        .param("canvas_height", "1024")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/task_id").asText();
    }
}

package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import java.util.Base64;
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

    private String token;
    private Long practiceId;

    @BeforeEach
    void registerUserAndPracticeRecord() throws Exception {
        token = registerAndGetToken("evaluation");
        practiceId = createPracticeRecord(token);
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
                .andExpect(jsonPath("$.data.task_id").value(startsWith("eval_")))
                .andExpect(jsonPath("$.data.practice_id").value(practiceId.toString()))
                .andExpect(jsonPath("$.data.status").value("queued"))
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
                .andExpect(jsonPath("$.data.model_version").value("mock-segformer-b2-v1"))
                .andExpect(jsonPath("$.data.target_char").value("永"))
                .andExpect(jsonPath("$.data.target_style_id").value("zhao_mengfu_kaishu"))
                .andExpect(jsonPath("$.data.capabilities.segmentation").value(true))
                .andExpect(jsonPath("$.data.capabilities.style_scoring").value(false))
                .andExpect(jsonPath("$.data.result.channels[0]").value("vec1"))
                .andExpect(jsonPath("$.data.result.mask_assets.vec1").value("/assets/evaluations/" + taskId + "/vec1.png"))
                .andExpect(jsonPath("$.data.result.overlay_url").value("/assets/evaluations/" + taskId + "/overlay.png"))
                .andExpect(jsonPath("$.data.result.annotations[0].type").value("stroke_hint"))
                .andExpect(jsonPath("$.data.result.annotations[0].label").value("横画保持平稳"))
                .andExpect(jsonPath("$.data.result.annotations[1].severity").value("warning"))
                .andExpect(jsonPath("$.data.result.feedback[0].message").value("Mock 分析完成：横画基本平稳，竖钩收笔可再果断。"));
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

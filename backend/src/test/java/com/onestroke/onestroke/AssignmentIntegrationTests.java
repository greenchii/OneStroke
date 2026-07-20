package com.onestroke.onestroke;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssignmentIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void pendingFilterReturnsOnlyUnsubmittedAssignments() throws Exception {
        String token = registerAndGetToken("assignment-pending-user");
        mockMvc.perform(post("/api/assignments/1/submissions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "image": "https://example.com/work.jpg"
                                }
                                """)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/assignments")
                        .param("status", "pending")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("pending"));
    }

    @Test
    void submissionCorrectionPathReturnsCorrectionBySubmissionId() throws Exception {
        String token = registerAndGetToken("assignment-correction-user");
        String submitResponse = mockMvc.perform(post("/api/assignments/1/submissions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "image": "https://example.com/correction-work.jpg"
                                }
                                """)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long submissionId = objectMapper.readTree(submitResponse).at("/data/submission/id").asLong();

        mockMvc.perform(get("/api/assignments/submissions/{submissionId}/correction", submissionId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.assignmentId").value(1))
                .andExpect(jsonPath("$.data.submission.id").value((int) submissionId))
                .andExpect(jsonPath("$.data.submission.status").value("submitted"));
    }

    private String registerAndGetToken(String account) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "account": "%s",
                                  "password": "password123",
                                  "name": "作业测试用户"
                                }
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode data = objectMapper.readTree(response).path("data");
        return data.path("token").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}

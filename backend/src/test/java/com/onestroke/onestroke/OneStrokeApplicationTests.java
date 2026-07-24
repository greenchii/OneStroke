package com.onestroke.onestroke;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class OneStrokeApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
    }

    @Test
    void registerAndLoginReturnToken() throws Exception {
        String account = "test-user-1";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456","name":"测试用户"}
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.name").value("测试用户"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456"}
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    void protectedApiRequiresToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userProfileAndPasswordCanUseUsersMePaths() throws Exception {
        String token = registerAndGetToken("users-me-path");

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "王小明",
                                  "grade": "五年级",
                                  "school": "北京市范例小学",
                                  "email": "wangming@example.com",
                                  "notificationEnabled": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("王小明"))
                .andExpect(jsonPath("$.data.email").value("wangming@example.com"))
                .andExpect(jsonPath("$.data.notificationEnabled").value(true));

        mockMvc.perform(patch("/api/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "oldPassword": "123456",
                                  "newPassword": "654321",
                                  "confirmPassword": "654321"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void courseListCanFilterByStyle() throws Exception {
        String token = registerAndGetToken("course-user");

        mockMvc.perform(get("/api/courses")
                        .header("Authorization", "Bearer " + token)
                        .param("style", "楷书"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].style").value("楷书"));
    }

    @Test
    void checkinStatsReturnContinuousDays() throws Exception {
        String token = registerAndGetToken("checkin-user");

        mockMvc.perform(post("/api/checkin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checked").value(true));

        mockMvc.perform(get("/api/checkin/stats")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.continuousDays").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.totalDays").value(greaterThanOrEqualTo(1)));
    }

    @Test
    void practiceRecordsPersistAnalysisContext() throws Exception {
        String token = registerAndGetToken("practice-context-user");

        mockMvc.perform(post("/api/practice/records")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "永字练习",
                                  "image": "/uploads/practice/context.png",
                                  "targetChar": "永",
                                  "targetStyleId": "zhao_mengfu_kaishu",
                                  "referenceId": "ref_yong_001",
                                  "canvasWidth": 1024,
                                  "canvasHeight": 768,
                                  "strokesJson": "{\\"strokes\\":[]}"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetChar").value("永"))
                .andExpect(jsonPath("$.data.targetStyleId").value("zhao_mengfu_kaishu"))
                .andExpect(jsonPath("$.data.referenceId").value("ref_yong_001"))
                .andExpect(jsonPath("$.data.canvasWidth").value(1024))
                .andExpect(jsonPath("$.data.canvasHeight").value(768))
                .andExpect(jsonPath("$.data.strokesJson").value("{\"strokes\":[]}"));
    }

    private String registerAndGetToken(String account) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456","name":"测试用户"}
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andReturn();
        return extractToken(result);
    }

    private String extractToken(MvcResult result) throws Exception {
        String json = result.getResponse().getContentAsString();
        int marker = json.indexOf("\"token\":\"");
        int start = marker + "\"token\":\"".length();
        int end = json.indexOf('"', start);
        return json.substring(start, end);
    }
}

package com.onestroke.onestroke;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeleteRecordsIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void physicallyDeletesPracticeRecordOwnedByCurrentUser() throws Exception {
        String token = registerAndGetToken();
        long id = createAndGetId("/api/practice/records", token, """
                {"title":"永字练习","image":"/uploads/practice/test.png"}
                """);

        mockMvc.perform(delete("/api/practice/records/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertEquals(0, countById("practice_records", id));
    }

    @Test
    void deletesPracticeRecordWithEvaluationResults() throws Exception {
        String token = registerAndGetToken();
        long id = createAndGetId("/api/practice/records", token, """
                {"title":"亮字练习","image":"/uploads/practice/test.png"}
                """);
        Long userId = jdbcTemplate.queryForObject("select user_id from practice_records where id = ?", Long.class, id);
        jdbcTemplate.update("""
                insert into practice_evaluations (
                    task_id, user_id, practice_id, course_id, status, target_char, target_style_id,
                    canvas_width, canvas_height, image_url, schema_version, model_version,
                    capabilities_json, result_json, asset_urls_json, latency_ms
                ) values (?, ?, ?, 'ouyang_xun_regular_100_beta', 'succeeded', '亮', 'ouyang_xun_regular_calli_tongji_beta',
                    1024, 1024, '/uploads/practice/test.png', 1, 'segformer-b2-v1',
                    '{}', '{}', '{}', 0)
                """, "eval_delete_" + id, userId, id);

        mockMvc.perform(delete("/api/practice/records/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertEquals(0, countById("practice_evaluations", id, "practice_id"));
        assertEquals(0, countById("practice_records", id));
    }

    @Test
    void physicallyDeletesWorkOwnedByCurrentUser() throws Exception {
        String token = registerAndGetToken();
        long id = createAndGetId("/api/works", token, """
                {"title":"测试作品","image":"/uploads/work/test.png"}
                """);

        mockMvc.perform(delete("/api/works/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertEquals(0, countById("works", id));
    }

    private String registerAndGetToken() throws Exception {
        String account = "delete-" + UUID.randomUUID();
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"%s","password":"123456","name":"删除测试"}
                                """.formatted(account)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/token").asText();
    }

    private long createAndGetId(String path, String token, String body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/data/id").asLong();
    }

    private int countById(String table, long id) {
        return jdbcTemplate.queryForObject("select count(*) from " + table + " where id = ?", Integer.class, id);
    }

    private int countById(String table, long id, String column) {
        return jdbcTemplate.queryForObject("select count(*) from " + table + " where " + column + " = ?", Integer.class, id);
    }
}

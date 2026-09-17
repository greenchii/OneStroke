package com.onestroke.onestroke.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpModelPracticeAnalysisClientTest {

    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void rejectsAssetUrlsOutsideTheConfiguredModelOrigin() {
        HttpModelPracticeAnalysisClient client = client("https://model.example.com/api");

        assertThatThrownBy(() -> client.resolveAssetUri("http://169.254.169.254/latest/meta-data"))
                .isInstanceOf(ModelApiException.class)
                .extracting("errorCode")
                .isEqualTo("MODEL_ASSET_URL_REJECTED");
        assertThatThrownBy(() -> client.resolveAssetUri("https://user@model.example.com/asset.png"))
                .isInstanceOf(ModelApiException.class);
    }

    @Test
    void acceptsRelativeAndAbsoluteUrlsOnlyOnTheConfiguredOrigin() {
        HttpModelPracticeAnalysisClient client = client("https://model.example.com/api/");

        assertThat(client.resolveAssetUri("/artifacts/overlay.png"))
                .isEqualTo(URI.create("https://model.example.com/artifacts/overlay.png"));
        assertThat(client.resolveAssetUri("https://model.example.com/artifacts/overlay.png"))
                .isEqualTo(URI.create("https://model.example.com/artifacts/overlay.png"));
        assertThatThrownBy(() -> client.resolveAssetUri("https://other.example.com/overlay.png"))
                .isInstanceOf(ModelApiException.class);
    }

    @Test
    void configuresThePromisedConnectTimeoutAndDisablesRedirects() {
        ModelApiProperties properties = properties("https://model.example.com", 4321);
        var httpClient = HttpModelPracticeAnalysisClient.createHttpClient(properties);

        assertThat(httpClient.connectTimeout()).contains(Duration.ofMillis(4321));
        assertThat(httpClient.followRedirects()).isEqualTo(java.net.http.HttpClient.Redirect.NEVER);
    }

    @Test
    void fetchesAuthenticatedCourseCatalog() throws Exception {
        AtomicReference<String> requestMethod = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/course-catalog", exchange -> {
            requestMethod.set(exchange.getRequestMethod());
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = """
                    {
                      "schema_version": 1,
                      "courses": [{
                        "course_id": "ouyang_xun_regular_100_beta",
                        "display_name": "欧阳询楷书·100字练习包（Beta）",
                        "style_id": "ouyang_xun_regular_calli_tongji_beta",
                        "source_dataset": "Calli-Tongji Beta",
                        "source_license": "CC-BY-NC-4.0",
                        "status": "beta_reference_pack",
                        "enabled": true,
                        "scoring_label": "参考结构匹配度",
                        "supported_character_count": 100,
                        "cache_available": true,
                        "characters": [{
                          "target_char": "永",
                          "reference_id": "ref_yong_001"
                        }]
                      }]
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        HttpModelPracticeAnalysisClient client = client("http://127.0.0.1:" + server.getAddress().getPort());

        ModelCourseCatalogResult result = client.fetchCourseCatalog();

        assertThat(requestMethod.get()).isEqualTo("GET");
        assertThat(authorization.get()).isEqualTo("Bearer test-api-key");
        assertThat(result.schemaVersion()).isEqualTo(1);
        assertThat(result.courses()).hasSize(1);
        assertThat(result.courses().getFirst().courseId()).isEqualTo("ouyang_xun_regular_100_beta");
        assertThat(result.courses().getFirst().characters().getFirst().targetChar()).isEqualTo("永");
        assertThat(result.courses().getFirst().characters().getFirst().referenceId()).isEqualTo("ref_yong_001");
    }

    @Test
    void preservesBaseUrlPathPrefixWhenFetchingCourseCatalog() throws Exception {
        AtomicReference<String> requestPath = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/course-catalog", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            byte[] body = """
                    {
                      "schema_version": 1,
                      "courses": []
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        HttpModelPracticeAnalysisClient client = client("http://127.0.0.1:" + server.getAddress().getPort() + "/api");

        client.fetchCourseCatalog();

        assertThat(requestPath.get()).isEqualTo("/api/course-catalog");
    }

    @Test
    void acceptsOnlyBoundedImageAssets() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/image", exchange -> {
            byte[] body = new byte[]{1, 2, 3};
            exchange.getResponseHeaders().add("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/text", exchange -> {
            byte[] body = "not an image".getBytes();
            exchange.getResponseHeaders().add("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/oversized", exchange -> {
            byte[] body = new byte[HttpModelPracticeAnalysisClient.MAX_ASSET_BYTES + 1];
            exchange.getResponseHeaders().add("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        HttpModelPracticeAnalysisClient client = client(baseUrl);

        assertThat(client.fetchAsset("/image").body()).containsExactly(1, 2, 3);
        assertThatThrownBy(() -> client.fetchAsset("/text"))
                .isInstanceOf(ModelApiException.class)
                .extracting("errorCode")
                .isEqualTo("MODEL_ASSET_TYPE_REJECTED");
        assertThatThrownBy(() -> client.fetchAsset("/oversized"))
                .isInstanceOf(ModelApiException.class)
                .extracting("errorCode")
                .isEqualTo("MODEL_ASSET_TOO_LARGE");
    }

    @Test
    void keepsExactRawAnalyzeJsonFromTheModel() throws Exception {
        String rawJson = """
                {
                  "task_id": "model-task-1",
                  "practice_id": "practice-1",
                  "status": "succeeded",
                  "schema_version": 1,
                  "model_version": "calligraphy-model-2026-08-27",
                  "course": {"course_id": "ouyang_xun_regular_100_beta", "target_char": "永"},
                  "reference": {"reference_id": "ref_yong_001", "target_char": "永"},
                  "scores": {"overall": 0.91},
                  "feedback": [],
                  "capabilities": {},
                  "overlay_url": "/artifacts/overlay.png",
                  "alignment_overlay_url": "/artifacts/alignment.png",
                  "segmentation": {
                    "char_mask_url": "/artifacts/char-mask.png",
                    "skeleton_mask_url": "/artifacts/skeleton-mask.png",
                    "ink_mask_url": "/artifacts/ink-mask.png",
                    "centerline_mask_url": "/artifacts/centerline-mask.png",
                    "contour_mask_url": "/artifacts/contour-mask.png",
                    "component_mask_url": "/artifacts/component-mask.png"
                  }
                }
                """;
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/analyze-course-practice", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = rawJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        HttpModelPracticeAnalysisClient client = client("http://127.0.0.1:" + server.getAddress().getPort());

        ModelPracticeAnalysisResult result = client.analyze(
                new MockMultipartFile("image", "practice.png", "image/png", new byte[]{1, 2, 3}),
                "practice-1",
                "ouyang_xun_regular_100_beta",
                "永");

        assertThat(requestBody.get()).contains("practice-1", "ouyang_xun_regular_100_beta", "永");
        assertThat(result.rawJson()).isEqualTo(rawJson);
        assertThat(result.reference()).containsEntry("reference_id", "ref_yong_001");
    }

    private HttpModelPracticeAnalysisClient client(String baseUrl) {
        return new HttpModelPracticeAnalysisClient(properties(baseUrl, 5000), new ObjectMapper());
    }

    private ModelApiProperties properties(String baseUrl, int connectTimeoutMs) {
        return new ModelApiProperties(
                baseUrl,
                "test-api-key",
                "ouyang_xun_regular_100_beta",
                connectTimeoutMs,
                5000);
    }
}

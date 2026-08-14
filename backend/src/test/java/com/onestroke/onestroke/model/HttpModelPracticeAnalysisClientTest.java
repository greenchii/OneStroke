package com.onestroke.onestroke.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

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

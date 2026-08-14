package com.onestroke.onestroke.model;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.model-api")
public record ModelApiProperties(
        String baseUrl,
        String apiKey,
        String defaultCourseId,
        int connectTimeoutMs,
        int readTimeoutMs
) {
    public ModelApiProperties {
        if (connectTimeoutMs <= 0) {
            connectTimeoutMs = 5000;
        }
        if (readTimeoutMs <= 0) {
            readTimeoutMs = 120000;
        }
    }

    public boolean enabled() {
        return baseUrl != null && !baseUrl.isBlank() && apiKey != null && !apiKey.isBlank();
    }
}

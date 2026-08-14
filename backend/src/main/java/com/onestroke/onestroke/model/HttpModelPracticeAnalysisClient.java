package com.onestroke.onestroke.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

@Component
@EnableConfigurationProperties(ModelApiProperties.class)
public class HttpModelPracticeAnalysisClient implements ModelPracticeAnalysisClient {

    private final ModelApiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public HttpModelPracticeAnalysisClient(ModelApiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMs()));
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(trimTrailingSlash(properties.baseUrl()))
                .build();
    }

    @Override
    public ModelPracticeAnalysisResult analyze(MultipartFile image, String practiceId, String courseId, String targetChar) {
        if (!properties.enabled()) {
            throw new ModelApiException(503, "MODEL_API_NOT_CONFIGURED", "Model API base URL or API key is not configured");
        }
        try {
            return restClient.post()
                    .uri("/analyze-course-practice")
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(requestBody(image, practiceId, courseId, targetChar))
                    .retrieve()
                    .body(ModelPracticeAnalysisResult.class);
        } catch (RestClientResponseException exception) {
            throw toModelApiException(exception);
        } catch (RestClientException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof SocketTimeoutException) {
                throw new ModelApiException(503, "MODEL_API_TIMEOUT", "Model API request timed out");
            }
            throw new ModelApiException(503, "MODEL_API_UNAVAILABLE", "Model API is unavailable");
        } catch (IOException exception) {
            throw new ModelApiException(400, "40001", "Practice image cannot be read");
        }
    }

    @Override
    public ModelPracticeAsset fetchAsset(String assetUrl) {
        if (!properties.enabled()) {
            throw new ModelApiException(503, "MODEL_API_NOT_CONFIGURED", "Model API base URL or API key is not configured");
        }
        try {
            ResponseEntity<byte[]> response = restClient.get()
                    .uri(assetUrl)
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .retrieve()
                    .toEntity(byte[].class);
            String contentType = response.getHeaders().getContentType() == null
                    ? MediaType.APPLICATION_OCTET_STREAM_VALUE
                    : response.getHeaders().getContentType().toString();
            return new ModelPracticeAsset(response.getBody() == null ? new byte[0] : response.getBody(), contentType);
        } catch (RestClientResponseException exception) {
            throw toModelApiException(exception);
        } catch (RestClientException exception) {
            throw new ModelApiException(503, "MODEL_API_UNAVAILABLE", "Model API is unavailable");
        }
    }

    private MultiValueMap<String, Object> requestBody(
            MultipartFile image,
            String practiceId,
            String courseId,
            String targetChar) throws IOException {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("image", new ByteArrayResource(image.getBytes()) {
            @Override
            public String getFilename() {
                return image.getOriginalFilename() == null ? "practice.png" : image.getOriginalFilename();
            }
        });
        body.add("practice_id", practiceId);
        body.add("course_id", courseId);
        body.add("target_char", targetChar);
        return body;
    }

    private ModelApiException toModelApiException(RestClientResponseException exception) {
        String body = exception.getResponseBodyAsString(StandardCharsets.UTF_8);
        try {
            Map<String, Object> parsed = objectMapper.readValue(body, Map.class);
            String errorCode = String.valueOf(parsed.getOrDefault("error_code", "MODEL_API_ERROR"));
            String message = String.valueOf(parsed.getOrDefault("error_message", "Model API request failed"));
            return new ModelApiException(exception.getStatusCode().value(), errorCode, message);
        } catch (IOException parseException) {
            return new ModelApiException(exception.getStatusCode().value(), "MODEL_API_ERROR", "Model API request failed");
        }
    }

    private static String trimTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}

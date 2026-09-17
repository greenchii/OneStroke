package com.onestroke.onestroke.model;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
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
@Slf4j
public class HttpModelPracticeAnalysisClient implements ModelPracticeAnalysisClient {

    static final int MAX_ASSET_BYTES = 10 * 1024 * 1024;

    private final ModelApiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final URI modelBaseUri;

    public HttpModelPracticeAnalysisClient(ModelApiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.modelBaseUri = parseModelBaseUri(properties.baseUrl());
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(createHttpClient(properties));
        requestFactory.setReadTimeout(Duration.ofMillis(Math.min(properties.readTimeoutMs(), 60_000)));
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(trimTrailingSlash(properties.baseUrl()))
                .build();
    }

    @Override
    public ModelCourseCatalogResult fetchCourseCatalog() {
        if (!properties.enabled()) {
            throw new ModelApiException(503, "MODEL_API_NOT_CONFIGURED", "Model API base URL or API key is not configured");
        }
        try {
            log.info("Fetching model course catalog from {}; apiKeyConfigured={}",
                    trimTrailingSlash(properties.baseUrl()) + "/course-catalog",
                    properties.apiKey() != null && !properties.apiKey().isBlank());
            return restClient.get()
                    .uri(resolveEndpointUri("course-catalog"))
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .retrieve()
                    .body(ModelCourseCatalogResult.class);
        } catch (RestClientResponseException exception) {
            throw toModelApiException(exception);
        } catch (RestClientException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof SocketTimeoutException) {
                throw new ModelApiException(503, "MODEL_API_TIMEOUT", "Model API request timed out");
            }
            throw new ModelApiException(503, "MODEL_API_UNAVAILABLE", "Model API is unavailable");
        }
    }

    @Override
    public ModelPracticeAnalysisResult analyze(MultipartFile image, String practiceId, String courseId, String targetChar) {
        if (!properties.enabled()) {
            throw new ModelApiException(503, "MODEL_API_NOT_CONFIGURED", "Model API base URL or API key is not configured");
        }
        MultiValueMap<String, Object> body;
        try {
            body = requestBody(image, practiceId, courseId, targetChar);
        } catch (IOException exception) {
            throw new ModelApiException(400, "40001", "Image file cannot be read");
        }
        try {
            String rawJson = restClient.post()
                    .uri(resolveEndpointUri("analyze-course-practice"))
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            if (rawJson == null || rawJson.isBlank()) {
                throw new ModelApiException(502, "MODEL_API_INVALID_RESPONSE", "Model API returned an empty response");
            }
            return objectMapper.readValue(rawJson, ModelPracticeAnalysisResult.class).withRawJson(rawJson);
        } catch (JsonProcessingException exception) {
            throw new ModelApiException(502, "MODEL_API_INVALID_RESPONSE", "Model API returned invalid JSON");
        } catch (RestClientResponseException exception) {
            throw toModelApiException(exception);
        } catch (RestClientException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof SocketTimeoutException) {
                throw new ModelApiException(503, "MODEL_API_TIMEOUT", "Model API request timed out");
            }
            throw new ModelApiException(503, "MODEL_API_UNAVAILABLE", "Model API is unavailable");
        }
    }

    @Override
    public ModelPracticeAsset fetchAsset(String assetUrl) {
        if (!properties.enabled()) {
            throw new ModelApiException(503, "MODEL_API_NOT_CONFIGURED", "Model API base URL or API key is not configured");
        }
        try {
            return restClient.get()
                    .uri(resolveAssetUri(assetUrl))
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new ModelApiException(
                                    response.getStatusCode().value(),
                                    "MODEL_ASSET_UNAVAILABLE",
                                    "Model asset request failed");
                        }
                        MediaType contentType = response.getHeaders().getContentType();
                        if (contentType == null || !"image".equalsIgnoreCase(contentType.getType())) {
                            throw new ModelApiException(
                                    502,
                                    "MODEL_ASSET_TYPE_REJECTED",
                                    "Model asset response is not an image");
                        }
                        long contentLength = response.getHeaders().getContentLength();
                        if (contentLength > MAX_ASSET_BYTES) {
                            throw new ModelApiException(
                                    502,
                                    "MODEL_ASSET_TOO_LARGE",
                                    "Model asset exceeds the size limit");
                        }
                        try {
                            byte[] body = readBounded(response.getBody());
                            return new ModelPracticeAsset(body, contentType.toString());
                        } catch (IOException exception) {
                            throw new ModelApiException(
                                    503,
                                    "MODEL_API_UNAVAILABLE",
                                    "Model asset cannot be read");
                        }
                    });
        } catch (RestClientResponseException exception) {
            throw toModelApiException(exception);
        } catch (RestClientException exception) {
            throw new ModelApiException(503, "MODEL_API_UNAVAILABLE", "Model API is unavailable");
        }
    }

    URI resolveAssetUri(String assetUrl) {
        URI resolved;
        try {
            resolved = modelBaseUri.resolve(URI.create(assetUrl)).normalize();
        } catch (IllegalArgumentException exception) {
            throw rejectedAssetUrl();
        }
        if (resolved.getUserInfo() != null
                || resolved.getFragment() != null
                || !sameOrigin(modelBaseUri, resolved)) {
            throw rejectedAssetUrl();
        }
        return resolved;
    }

    URI resolveEndpointUri(String endpointPath) {
        String normalizedBase = trimTrailingSlash(properties.baseUrl());
        String normalizedPath = endpointPath.startsWith("/") ? endpointPath.substring(1) : endpointPath;
        return URI.create(normalizedBase + "/" + normalizedPath);
    }

    static HttpClient createHttpClient(ModelApiProperties properties) {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.connectTimeoutMs()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    private static URI parseModelBaseUri(String baseUrl) {
        try {
            URI uri = URI.create(trimTrailingSlash(baseUrl));
            if (uri.getHost() == null
                    || uri.getUserInfo() != null
                    || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
                throw new IllegalArgumentException("invalid model base URL");
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            return URI.create("http://model-api-not-configured.invalid");
        }
    }

    private static boolean sameOrigin(URI first, URI second) {
        return first.getScheme().equalsIgnoreCase(second.getScheme())
                && first.getHost().equalsIgnoreCase(second.getHost())
                && effectivePort(first) == effectivePort(second);
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() >= 0) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static ModelApiException rejectedAssetUrl() {
        return new ModelApiException(
                502,
                "MODEL_ASSET_URL_REJECTED",
                "Model asset URL is outside the configured model service");
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        try (input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) >= 0) {
                total += read;
                if (total > MAX_ASSET_BYTES) {
                    throw new ModelApiException(
                            502,
                            "MODEL_ASSET_TOO_LARGE",
                            "Model asset exceeds the size limit");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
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

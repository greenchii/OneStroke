package com.onestroke.onestroke;

import com.aliyun.sdk.service.oss2.OSSClient;
import com.onestroke.onestroke.config.OssClientConfig;
import com.onestroke.onestroke.config.OssProperties;
import com.onestroke.onestroke.storage.AliyunOssObjectStorageGateway;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class OssLiveSmokeTest {

    private static final List<String> REQUIRED_ENVIRONMENT_VARIABLES = List.of(
            "ALIYUN_OSS_ACCESS_KEY_ID",
            "ALIYUN_OSS_ACCESS_KEY_SECRET",
            "ALIYUN_OSS_REGION",
            "ALIYUN_OSS_ENDPOINT",
            "ALIYUN_OSS_BUCKET",
            "ALIYUN_OSS_PUBLIC_BASE_URL");
    private static final byte[] MINIMAL_PNG = {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
            0x00, 0x00, 0x00, 0x0d, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1f, 0x15, (byte) 0xc4,
            (byte) 0x89, 0x00, 0x00, 0x00, 0x0d, 0x49, 0x44, 0x41,
            0x54, 0x08, (byte) 0xd7, 0x63, (byte) 0xf8, (byte) 0xcf,
            (byte) 0xc0, (byte) 0xf0, 0x1f, 0x00, 0x05, 0x00, 0x01,
            (byte) 0xff, (byte) 0x89, (byte) 0x99, 0x3d, 0x1d, 0x00,
            0x00, 0x00, 0x00, 0x49, 0x45, 0x4e, 0x44, (byte) 0xae,
            0x42, 0x60, (byte) 0x82
    };

    @Test
    void uploadsReadsAndDeletesAnObjectWhenAllOssEnvironmentVariablesArePresent()
            throws Exception {
        assumeTrue(REQUIRED_ENVIRONMENT_VARIABLES.stream()
                        .map(System::getenv)
                        .allMatch(value -> value != null && !value.isBlank()),
                "OSS live smoke requires all six ALIYUN_OSS_* environment variables");

        OssProperties properties = propertiesFromEnvironment();
        LocalDate today = LocalDate.now();
        String objectKey = "smoke/%d/%02d/%02d/%s.png".formatted(
                today.getYear(), today.getMonthValue(), today.getDayOfMonth(), UUID.randomUUID());
        OSSClient client = new OssClientConfig().ossClient(properties);
        ObjectStorageGateway gateway = new AliyunOssObjectStorageGateway(client, properties);

        try {
            gateway.put(objectKey, new ByteArrayInputStream(MINIMAL_PNG));
            HttpRequest request = HttpRequest.newBuilder(publicUrl(properties, objectKey))
                    .GET()
                    .build();
            HttpResponse<byte[]> response = HttpClient.newHttpClient().send(
                    request, HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, response.statusCode());
            assertTrue(response.body().length > 0);
        } finally {
            try {
                gateway.delete(objectKey);
            } finally {
                client.close();
            }
        }
    }

    private static OssProperties propertiesFromEnvironment() {
        OssProperties properties = new OssProperties();
        properties.setAccessKeyId(System.getenv("ALIYUN_OSS_ACCESS_KEY_ID"));
        properties.setAccessKeySecret(System.getenv("ALIYUN_OSS_ACCESS_KEY_SECRET"));
        properties.setRegion(System.getenv("ALIYUN_OSS_REGION"));
        properties.setEndpoint(System.getenv("ALIYUN_OSS_ENDPOINT"));
        properties.setBucket(System.getenv("ALIYUN_OSS_BUCKET"));
        properties.setPublicBaseUrl(System.getenv("ALIYUN_OSS_PUBLIC_BASE_URL"));
        return properties;
    }

    private static URI publicUrl(OssProperties properties, String objectKey) {
        return URI.create(properties.getPublicBaseUrl().replaceFirst("/+$", "") + "/" + objectKey);
    }
}

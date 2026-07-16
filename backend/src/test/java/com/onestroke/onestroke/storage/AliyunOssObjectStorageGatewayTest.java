package com.onestroke.onestroke.storage;

import com.aliyun.sdk.service.oss2.OSSClient;
import com.aliyun.sdk.service.oss2.models.DeleteObjectRequest;
import com.aliyun.sdk.service.oss2.models.PutObjectRequest;
import com.onestroke.onestroke.config.OssProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AliyunOssObjectStorageGatewayTest {

    @Mock
    private OSSClient client;

    private AliyunOssObjectStorageGateway gateway;

    @BeforeEach
    void setUp() {
        OssProperties properties = new OssProperties();
        properties.setBucket("2026summer");
        gateway = new AliyunOssObjectStorageGateway(client, properties);
    }

    @Test
    void putUsesConfiguredBucketAndObjectKey() {
        gateway.put("work/2026/07/16/id.png", new ByteArrayInputStream(new byte[]{1}));

        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(captor.capture());
        assertEquals("2026summer", captor.getValue().bucket());
        assertEquals("work/2026/07/16/id.png", captor.getValue().key());
    }

    @Test
    void deleteUsesConfiguredBucketAndObjectKey() {
        gateway.delete("work/2026/07/16/id.png");

        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(client).deleteObject(captor.capture());
        assertEquals("2026summer", captor.getValue().bucket());
        assertEquals("work/2026/07/16/id.png", captor.getValue().key());
    }
}

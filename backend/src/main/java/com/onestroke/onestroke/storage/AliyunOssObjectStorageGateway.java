package com.onestroke.onestroke.storage;

import com.aliyun.sdk.service.oss2.OSSClient;
import com.aliyun.sdk.service.oss2.models.DeleteObjectRequest;
import com.aliyun.sdk.service.oss2.models.PutObjectRequest;
import com.aliyun.sdk.service.oss2.transport.BinaryData;
import com.onestroke.onestroke.config.OssProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.InputStream;

@Component
@RequiredArgsConstructor
public class AliyunOssObjectStorageGateway implements ObjectStorageGateway {

    private final OSSClient client;
    private final OssProperties properties;

    @Override
    public void put(String objectKey, InputStream inputStream) {
        client.putObject(PutObjectRequest.newBuilder()
                .bucket(properties.getBucket())
                .key(objectKey)
                .body(BinaryData.fromStream(inputStream))
                .build());
    }

    @Override
    public void delete(String objectKey) {
        client.deleteObject(DeleteObjectRequest.newBuilder()
                .bucket(properties.getBucket())
                .key(objectKey)
                .build());
    }
}

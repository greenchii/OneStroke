package com.onestroke.onestroke.config;

import com.aliyun.sdk.service.oss2.OSSClient;
import com.aliyun.sdk.service.oss2.credentials.StaticCredentialsProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(OssProperties.class)
public class OssClientConfig {

    @Bean(destroyMethod = "close")
    public OSSClient ossClient(OssProperties properties) {
        return OSSClient.newBuilder()
                .credentialsProvider(new StaticCredentialsProvider(
                        properties.getAccessKeyId(), properties.getAccessKeySecret()))
                .region(properties.getRegion())
                .endpoint(properties.getEndpoint())
                .build();
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}

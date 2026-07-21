package com.onestroke.onestroke.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties("app.storage")
public class StorageProperties {

    private String location = "uploads";
    private String publicBaseUrl = "/uploads";
}

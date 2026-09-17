package com.onestroke.onestroke.model;

import org.springframework.web.multipart.MultipartFile;

public interface ModelPracticeAnalysisClient {
    ModelCourseCatalogResult fetchCourseCatalog();

    ModelPracticeAnalysisResult analyze(
            MultipartFile image,
            String practiceId,
            String courseId,
            String targetChar);

    ModelPracticeAsset fetchAsset(String assetUrl);
}

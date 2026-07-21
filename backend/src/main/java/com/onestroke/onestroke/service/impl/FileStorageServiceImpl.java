package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.config.StorageProperties;
import com.onestroke.onestroke.service.FileStorageService;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import com.onestroke.onestroke.vo.FileUploadVo;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class FileStorageServiceImpl implements FileStorageService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final Set<String> SCENES = Set.of(
            "work", "practice", "post", "chat", "assignment", "avatar");
    private static final Map<String, String> TYPE_BY_EXTENSION = Map.of(
            "jpg", "image/jpeg", "jpeg", "image/jpeg",
            "png", "image/png", "webp", "image/webp");

    private final ObjectStorageGateway gateway;
    private final StorageProperties properties;
    private final Clock clock;

    @Override
    public FileUploadVo upload(MultipartFile file, String scene) {
        validateFile(file);
        String normalizedScene = normalizeScene(scene);
        String extension = extensionOf(file.getOriginalFilename());
        String contentType = TYPE_BY_EXTENSION.get(extension);
        validateImageType(contentType, file.getContentType());

        LocalDate date = LocalDate.now(clock);
        String objectKey = "%s/%04d/%02d/%02d/%s.%s".formatted(
                normalizedScene, date.getYear(), date.getMonthValue(), date.getDayOfMonth(), UUID.randomUUID(), extension);
        try (InputStream inputStream = file.getInputStream()) {
            gateway.put(objectKey, inputStream);
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }

        String baseUrl = properties.getPublicBaseUrl().replaceFirst("/+$", "");
        return new FileUploadVo(baseUrl + "/" + objectKey, file.getOriginalFilename(), file.getSize(), contentType);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid file");
        }
    }

    private String normalizeScene(String scene) {
        if (scene == null || scene.isBlank()) {
            return "work";
        }
        if (!SCENES.contains(scene)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid upload scene");
        }
        return scene;
    }

    private String extensionOf(String filename) {
        if (filename == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "File extension is required");
        }
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "File extension is required");
        }
        return filename.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }

    private void validateImageType(String expectedContentType, String actualContentType) {
        if (expectedContentType == null || !expectedContentType.equals(actualContentType)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Unsupported image type");
        }
    }
}

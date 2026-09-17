package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.config.StorageProperties;
import com.onestroke.onestroke.service.FileStorageService;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import com.onestroke.onestroke.vo.FileUploadVo;
import java.io.ByteArrayInputStream;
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
            "work", "practice", "post", "chat", "assignment", "avatar", "analysis");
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

        String objectKey = objectKey(normalizedScene, extension);
        try (InputStream inputStream = file.getInputStream()) {
            gateway.put(objectKey, inputStream);
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }

        return new FileUploadVo(publicUrl(objectKey), file.getOriginalFilename(), file.getSize(), contentType);
    }

    @Override
    public FileUploadVo upload(byte[] body, String filename, String contentType, String scene) {
        if (body == null || body.length == 0 || body.length > MAX_FILE_SIZE) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid file");
        }
        String extension = extensionOf(filename);
        validateImageType(TYPE_BY_EXTENSION.get(extension), contentType);
        String objectKey = objectKey(normalizeScene(scene), extension);
        try (InputStream input = new ByteArrayInputStream(body)) {
            gateway.put(objectKey, input);
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
        return new FileUploadVo(publicUrl(objectKey), filename, body.length, contentType);
    }

    @Override
    public byte[] read(String publicUrl) {
        try {
            return gateway.get(objectKeyFromPublicUrl(publicUrl));
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    @Override
    public void delete(String publicUrl) {
        try {
            gateway.delete(objectKeyFromPublicUrl(publicUrl));
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    private String objectKeyFromPublicUrl(String publicUrl) {
        String baseUrl = properties.getPublicBaseUrl().replaceFirst("/+$", "");
        if (publicUrl == null || !publicUrl.startsWith(baseUrl + "/")) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
        return publicUrl.substring(baseUrl.length() + 1);
    }

    private String objectKey(String scene, String extension) {
        LocalDate date = LocalDate.now(clock);
        return "%s/%04d/%02d/%02d/%s.%s".formatted(
                scene, date.getYear(), date.getMonthValue(), date.getDayOfMonth(), UUID.randomUUID(), extension);
    }

    private String publicUrl(String objectKey) {
        return properties.getPublicBaseUrl().replaceFirst("/+$", "") + "/" + objectKey;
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

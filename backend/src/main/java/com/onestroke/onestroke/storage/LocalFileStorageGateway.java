package com.onestroke.onestroke.storage;

import com.onestroke.onestroke.config.StorageProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.stereotype.Component;

@Component
public class LocalFileStorageGateway implements ObjectStorageGateway {

    private final Path root;

    public LocalFileStorageGateway(StorageProperties properties) {
        this.root = Path.of(properties.getLocation()).toAbsolutePath().normalize();
    }

    @Override
    public void put(String objectKey, InputStream inputStream) {
        Path target = resolveInsideRoot(objectKey);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to store file", exception);
        }
    }

    @Override
    public byte[] get(String objectKey) {
        try {
            return Files.readAllBytes(resolveInsideRoot(objectKey));
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read file", exception);
        }
    }

    @Override
    public void delete(String objectKey) {
        try {
            Files.deleteIfExists(resolveInsideRoot(objectKey));
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to delete file", exception);
        }
    }

    private Path resolveInsideRoot(String objectKey) {
        Path target = root.resolve(objectKey).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage path");
        }
        return target;
    }
}

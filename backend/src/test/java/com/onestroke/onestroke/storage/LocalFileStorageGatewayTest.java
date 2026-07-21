package com.onestroke.onestroke.storage;

import com.onestroke.onestroke.config.StorageProperties;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LocalFileStorageGatewayTest {

    @TempDir
    Path tempDir;

    private LocalFileStorageGateway gateway;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties();
        properties.setLocation(tempDir.toString());
        gateway = new LocalFileStorageGateway(properties);
    }

    @Test
    void writesAndDeletesFilesInsideConfiguredRoot() throws Exception {
        byte[] content = {1, 2, 3};
        String objectKey = "practice/2026/07/21/test.png";

        gateway.put(objectKey, new ByteArrayInputStream(content));

        Path saved = tempDir.resolve(objectKey);
        assertArrayEquals(content, Files.readAllBytes(saved));

        gateway.delete(objectKey);
        assertFalse(Files.exists(saved));
    }

    @Test
    void rejectsPathsOutsideConfiguredRoot() {
        assertThrows(IllegalArgumentException.class,
                () -> gateway.put("../outside.png", new ByteArrayInputStream(new byte[]{1})));
        assertThrows(IllegalArgumentException.class,
                () -> gateway.delete("../outside.png"));
    }
}

package com.onestroke.onestroke.service;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.config.OssProperties;
import com.onestroke.onestroke.service.impl.FileStorageServiceImpl;
import com.onestroke.onestroke.storage.ObjectStorageGateway;
import com.onestroke.onestroke.vo.FileUploadVo;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceImplTest {

    @Mock
    private ObjectStorageGateway gateway;

    private FileStorageService service;

    @BeforeEach
    void setUp() {
        OssProperties properties = new OssProperties();
        properties.setPublicBaseUrl("https://2026summer.oss-cn-shanghai.aliyuncs.com///");
        Clock clock = Clock.fixed(Instant.parse("2026-07-16T00:00:00Z"), ZoneId.of("Asia/Shanghai"));
        service = new FileStorageServiceImpl(gateway, properties, clock);
    }

    @Test
    void uploadsValidatedImageWithDatedObjectKeyAndPublicUrl() {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", new byte[]{1, 2, 3});

        FileUploadVo result = service.upload(file, "avatar");

        assertEquals("avatar.png", result.name());
        assertEquals(3L, result.size());
        assertEquals("image/png", result.contentType());
        assertTrue(result.url().startsWith("https://2026summer.oss-cn-shanghai.aliyuncs.com/avatar/2026/07/16/"));
        verify(gateway).put(matches("avatar/2026/07/16/[0-9a-f-]{36}\\.png"), any(InputStream.class));
    }

    @Test
    void defaultsBlankSceneToWork() {
        MockMultipartFile file = new MockMultipartFile("file", "image.webp", "image/webp", new byte[]{1});

        service.upload(file, " ");

        verify(gateway).put(matches("work/2026/07/16/[0-9a-f-]{36}\\.webp"), any(InputStream.class));
    }

    @Test
    void rejectsInvalidUploadParameters() {
        assertBadRequest(new MockMultipartFile("file", "empty.png", "image/png", new byte[0]), "work");
        assertBadRequest(new MockMultipartFile("file", "large.png", "image/png", new byte[10 * 1024 * 1024 + 1]), "work");
        assertBadRequest(new MockMultipartFile("file", "image.png", "image/png", new byte[]{1}), "unknown");
        assertBadRequest(new MockMultipartFile("file", "image", "image/png", new byte[]{1}), "work");
        assertBadRequest(new MockMultipartFile("file", "image.gif", "image/gif", new byte[]{1}), "work");
        assertBadRequest(new MockMultipartFile("file", "image.gif", "image/png", new byte[]{1}), "work");
        assertBadRequest(new MockMultipartFile("file", "image.png", "image/jpeg", new byte[]{1}), "work");
    }

    @Test
    void translatesGatewayFailureToSanitizedInternalError() {
        doThrow(new RuntimeException("AccessKey=AK Secret=SK SDK request details"))
                .when(gateway).put(any(String.class), any(InputStream.class));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.upload(new MockMultipartFile("file", "image.png", "image/png", new byte[]{1}), "work"));

        assertEquals(ErrorCode.INTERNAL_ERROR, exception.getErrorCode());
        assertFalse(exception.getMessage().contains("AccessKey"));
        assertFalse(exception.getMessage().contains("Secret"));
        assertFalse(exception.getMessage().contains("SDK request details"));
    }

    @Test
    void closesMultipartInputStreamAfterGatewayReturns() {
        TrackingMultipartFile file = new TrackingMultipartFile("image.png", "image/png", new byte[]{1});

        service.upload(file, "work");

        assertTrue(file.stream.closed);
    }

    private void assertBadRequest(MultipartFile file, String scene) {
        BusinessException exception = assertThrows(BusinessException.class, () -> service.upload(file, scene));
        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
    }

    private static final class TrackingMultipartFile extends MockMultipartFile {
        private final TrackingInputStream stream;

        private TrackingMultipartFile(String originalFilename, String contentType, byte[] content) {
            super("file", originalFilename, contentType, content);
            stream = new TrackingInputStream(content);
        }

        @Override
        public InputStream getInputStream() throws IOException {
            return stream;
        }
    }

    private static final class TrackingInputStream extends ByteArrayInputStream {
        private boolean closed;

        private TrackingInputStream(byte[] buffer) {
            super(buffer);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}

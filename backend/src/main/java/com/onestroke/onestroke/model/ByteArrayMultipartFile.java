package com.onestroke.onestroke.model;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import org.springframework.web.multipart.MultipartFile;

public final class ByteArrayMultipartFile implements MultipartFile {
    private final String name;
    private final String filename;
    private final String contentType;
    private final byte[] body;

    public ByteArrayMultipartFile(String name, String filename, String contentType, byte[] body) {
        this.name = name;
        this.filename = filename;
        this.contentType = contentType;
        this.body = body.clone();
    }

    @Override public String getName() { return name; }
    @Override public String getOriginalFilename() { return filename; }
    @Override public String getContentType() { return contentType; }
    @Override public boolean isEmpty() { return body.length == 0; }
    @Override public long getSize() { return body.length; }
    @Override public byte[] getBytes() { return body.clone(); }
    @Override public InputStream getInputStream() { return new ByteArrayInputStream(body); }
    @Override public void transferTo(java.io.File dest) throws java.io.IOException {
        java.nio.file.Files.write(dest.toPath(), body);
    }
}

package com.onestroke.onestroke.service;

import com.onestroke.onestroke.vo.FileUploadVo;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    FileUploadVo upload(MultipartFile file, String scene);

    FileUploadVo upload(byte[] body, String filename, String contentType, String scene);

    byte[] read(String publicUrl);

    void delete(String publicUrl);
}

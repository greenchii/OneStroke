package com.onestroke.onestroke.service;

import com.onestroke.onestroke.vo.FileUploadVo;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    FileUploadVo upload(MultipartFile file, String scene);
}

package com.connect11.server.domain.file.controller;

import com.connect11.server.domain.file.dto.FileUploadResponse;
import com.connect11.server.domain.file.entity.FileType;
import com.connect11.server.domain.file.service.FileService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @PostMapping("/admin/files/images")
    public ResponseEntity<ApiResponse<FileUploadResponse>> uploadItemImage(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(201).body(ApiResponse.ok(ApiSpec.ITEM_IMAGE_UPLOAD,
                fileService.upload(file, FileType.ITEM_IMAGE)));
    }

}

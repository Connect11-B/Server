package com.connect11.server.domain.file.controller;

import com.connect11.server.domain.file.dto.FileUploadResponse;
import com.connect11.server.domain.file.entity.FileType;
import com.connect11.server.domain.file.service.FileService;
import com.connect11.server.domain.file.service.FileService.ImageContent;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    @PostMapping("/files/signatures")
    public ResponseEntity<ApiResponse<FileUploadResponse>> uploadSignature(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(201).body(ApiResponse.ok(ApiSpec.SIGNATURE_UPLOAD,
                fileService.upload(file, FileType.SIGNATURE)));
    }

    @GetMapping("/files/images/{fileId}")
    public ResponseEntity<byte[]> readItemImage(@PathVariable long fileId) {
        ImageContent image = fileService.readPublicImage(fileId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.setContentDisposition(ContentDisposition.inline().filename("item-image.png", StandardCharsets.UTF_8).build());
        headers.setContentLength(image.bytes().length);
        headers.setCacheControl(image.fallback()
                ? "public, max-age=60, s-maxage=300"
                : "public, max-age=86400, s-maxage=31536000, immutable");
        return ResponseEntity.ok().headers(headers).body(image.bytes());
    }
}

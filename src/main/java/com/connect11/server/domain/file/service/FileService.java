package com.connect11.server.domain.file.service;

import com.connect11.server.domain.file.dto.FileUploadResponse;
import com.connect11.server.domain.file.entity.FileType;
import com.connect11.server.domain.file.entity.StoredFile;
import com.connect11.server.domain.file.exception.FileErrorCode;
import com.connect11.server.domain.file.repository.StoredFileRepository;
import com.connect11.server.global.exception.BusinessException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.NoSuchFileException;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileService {

    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 25_000_000L;
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
    private final StoredFileRepository fileRepository;
    private final FileStorageService storageService;

    public FileService(StoredFileRepository fileRepository, FileStorageService storageService) {
        this.fileRepository = fileRepository;
        this.storageService = storageService;
    }

    @Transactional
    public FileUploadResponse upload(MultipartFile upload, FileType type) {
        if (upload == null || upload.isEmpty() || upload.getSize() == 0) {
            throw new BusinessException(FileErrorCode.INVALID_FILE);
        }
        if (upload.getSize() > MAX_SIZE) {
            throw new BusinessException(FileErrorCode.FILE_TOO_LARGE);
        }
        byte[] content;
        try {
            content = upload.getBytes();
        } catch (IOException exception) {
            throw new BusinessException(FileErrorCode.INVALID_FILE);
        }
        if (content.length > MAX_SIZE) {
            throw new BusinessException(FileErrorCode.FILE_TOO_LARGE);
        }
        if (!isPng(content)) {
            throw new BusinessException(FileErrorCode.INVALID_FILE);
        }
        String originalFilename = originalFilename(upload.getOriginalFilename());
        String storageFilename = storageService.store(content);
        try {
            StoredFile file = fileRepository.saveAndFlush(
                    StoredFile.create(type, originalFilename, storageFilename, content.length));
            String url = type == FileType.ITEM_IMAGE ? "/api/v1/files/images/" + file.getId() : null;
            return new FileUploadResponse(file.getId(), url);
        } catch (RuntimeException exception) {
            storageService.delete(storageFilename);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public ImageContent readPublicImage(long fileId) {
        Optional<StoredFile> file = fileRepository.findById(fileId);
        if (file.isEmpty()) {
            return defaultImage();
        }
        StoredFile storedFile = file.get();
        if (storedFile.getType() != FileType.ITEM_IMAGE) {
            throw new BusinessException(FileErrorCode.FILE_NOT_FOUND);
        }
        try {
            return new ImageContent(storageService.read(storedFile.getStorageFilename()), false);
        } catch (IOException exception) {
            if (exception instanceof NoSuchFileException) {
                return defaultImage();
            }
            throw new BusinessException(FileErrorCode.FILE_READ_FAILED);
        }
    }

    private static boolean isPng(byte[] bytes) {
        if (bytes.length < 24) {
            return false;
        }
        for (int index = 0; index < PNG_SIGNATURE.length; index++) {
            if (bytes[index] != PNG_SIGNATURE[index]) {
                return false;
            }
        }
        int width = ByteBuffer.wrap(bytes, 16, 4).getInt();
        int height = ByteBuffer.wrap(bytes, 20, 4).getInt();
        if (width < 1 || height < 1 || (long) width * height > MAX_IMAGE_PIXELS) {
            return false;
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            return image != null && image.getWidth() == width && image.getHeight() == height;
        } catch (IOException | RuntimeException exception) {
            return false;
        }
    }

    private static String originalFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new BusinessException(FileErrorCode.INVALID_FILE);
        }
        String clean = filename.replace('\\', '/');
        clean = clean.substring(clean.lastIndexOf('/') + 1).trim();
        if (clean.isBlank() || clean.length() > 255 || clean.indexOf('\0') >= 0) {
            throw new BusinessException(FileErrorCode.INVALID_FILE);
        }
        return clean;
    }

    private static ImageContent defaultImage() {
        try {
            return new ImageContent(new ClassPathResource("static/default-item-image.png").getContentAsByteArray(), true);
        } catch (IOException exception) {
            throw new BusinessException(FileErrorCode.FILE_READ_FAILED);
        }
    }

    public record ImageContent(byte[] bytes, boolean fallback) {
    }
}

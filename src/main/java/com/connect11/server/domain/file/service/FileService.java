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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
        long id = storePng(type, originalFilename, content);
        return new FileUploadResponse(id, "/api/v1/files/images/" + id);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long storeRentalSignature(byte[] validatedPng) {
        return storePng(FileType.RENTAL_SIGNATURE, "signature.png", validatedPng);
    }

    private long storePng(FileType type, String originalFilename, byte[] content) {
        String filename = storageService.store(type, content);
        // 파일 메타데이터가 저장된 뒤 대여 신청이 실패해도 실제 파일을 함께 정리한다.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    storageService.delete(type, filename);
                }
            }
        });
        return fileRepository.saveAndFlush(StoredFile.create(type, originalFilename, filename, content.length)).getId();
    }

    @Transactional(readOnly = true)
    public byte[] readRentalSignature(long fileId) {
        StoredFile signature = fileRepository.findByIdAndType(fileId, FileType.RENTAL_SIGNATURE)
                .orElseThrow(() -> new BusinessException(FileErrorCode.FILE_NOT_FOUND));
        try {
            return storageService.read(signature.getType(), signature.getStorageFilename());
        } catch (NoSuchFileException exception) {
            throw new BusinessException(FileErrorCode.FILE_NOT_FOUND);
        } catch (IOException exception) {
            throw new BusinessException(FileErrorCode.FILE_READ_FAILED);
        }
    }

    @Transactional(readOnly = true)
    public ImageContent readPublicImage(long fileId) {
        Optional<StoredFile> file = fileRepository.findByIdAndType(fileId, FileType.ITEM_IMAGE);
        if (file.isEmpty()) {
            return defaultImage();
        }
        try {
            return new ImageContent(storageService.read(FileType.ITEM_IMAGE, file.get().getStorageFilename()), false);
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

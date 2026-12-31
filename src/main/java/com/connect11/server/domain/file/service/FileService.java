package com.connect11.server.domain.file.service;

import com.connect11.server.domain.document.service.RentalApplicationCipher;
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
import java.util.Arrays;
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
    private final RentalApplicationCipher applicationCipher;

    public FileService(StoredFileRepository fileRepository, FileStorageService storageService,
                       RentalApplicationCipher applicationCipher) {
        this.fileRepository = fileRepository;
        this.storageService = storageService;
        this.applicationCipher = applicationCipher;
    }

    @Transactional
    public FileUploadResponse upload(MultipartFile upload, FileType type) {
        if (type != FileType.ITEM_IMAGE || upload == null || upload.isEmpty() || upload.getSize() == 0) {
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
        long id = store(type, originalFilename, content);
        return new FileUploadResponse(id, "/api/v1/files/images/" + id);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long storeRentalSignature(byte[] validatedPng) {
        // 서명 파일 ID가 인증 데이터에 필요하므로 동일 트랜잭션에서 메타데이터를 먼저 저장한다.
        FileType type = FileType.RENTAL_SIGNATURE;
        String filename = storageService.newFilename(type);
        StoredFile file = fileRepository.saveAndFlush(StoredFile.create(type, "signature.png", filename,
                applicationCipher.encryptedSize(validatedPng.length)));
        byte[] encrypted = applicationCipher.encryptSignature(file.getId(), validatedPng);
        writeFile(type, filename, encrypted);
        return file.getId();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long storeRentalApplication(long signatureFileId, byte[] pdf) {
        byte[] encrypted = applicationCipher.encrypt(signatureFileId, pdf);
        return store(FileType.RENTAL_APPLICATION, "application.pdf", encrypted);
    }

    private long store(FileType type, String originalFilename, byte[] content) {
        String filename = storageService.newFilename(type);
        writeFile(type, filename, content);
        return fileRepository.saveAndFlush(StoredFile.create(type, originalFilename, filename, content.length)).getId();
    }

    private void writeFile(FileType type, String filename, byte[] content) {
        storageService.store(type, filename, content);
        // 파일 메타데이터가 저장된 뒤 대여 신청이 실패해도 실제 파일을 함께 정리한다.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    storageService.delete(type, filename);
                }
            }
        });
    }

    @Transactional(readOnly = true)
    public byte[] readRentalSignature(long fileId) {
        StoredFile file = privateFile(fileId, FileType.RENTAL_SIGNATURE);
        byte[] content = readPrivateFile(file);
        return file.isLegacySignature() ? content : applicationCipher.decryptSignature(fileId, content);
    }

    @Transactional(readOnly = true)
    public byte[] readRentalApplication(long fileId, long signatureFileId) {
        StoredFile file = privateFile(fileId, FileType.RENTAL_APPLICATION);
        return applicationCipher.decrypt(signatureFileId, readPrivateFile(file));
    }

    private StoredFile privateFile(long fileId, FileType type) {
        return fileRepository.findByIdAndType(fileId, type)
                .orElseThrow(() -> new BusinessException(FileErrorCode.FILE_NOT_FOUND));
    }

    private byte[] readPrivateFile(StoredFile file) {
        try {
            // 암호화 전 형식은 DB에 등록된 기존 PNG에만 허용한다. 복호화 실패 시 평문으로 재시도하지 않는다.
            if (file.isLegacySignature()) {
                byte[] png = storageService.readLegacySignature(file.getStorageFilename());
                if (png.length != file.getSizeBytes() || !isPng(png)) {
                    throw new BusinessException(FileErrorCode.FILE_READ_FAILED);
                }
                return png;
            }
            return storageService.read(file.getType(), file.getStorageFilename());
        } catch (NoSuchFileException exception) {
            throw new BusinessException(FileErrorCode.FILE_NOT_FOUND);
        } catch (IOException exception) {
            throw new BusinessException(FileErrorCode.FILE_READ_FAILED);
        }
    }

    @Transactional
    public Optional<Long> encryptNextLegacySignature(long afterId) {
        return fileRepository.findFirstByTypeAndIdGreaterThanAndStorageFilenameEndingWithOrderByIdAsc(
                FileType.RENTAL_SIGNATURE, afterId, ".png").map(file -> {
            String original = file.getStorageFilename();
            byte[] png = readPrivateFile(file);
            byte[] encrypted = applicationCipher.encryptSignature(file.getId(), png);
            String filename = storageService.newFilename(FileType.RENTAL_SIGNATURE);
            writeFile(FileType.RENTAL_SIGNATURE, filename, encrypted);

            // PDF도 이 ID로 인증하므로 기존 행을 유지하고, 디스크에서 다시 읽어 원본과 대조한다.
            file.replaceLegacySignature(filename, encrypted.length);
            if (!Arrays.equals(png, applicationCipher.decryptSignature(file.getId(), readPrivateFile(file)))) {
                throw new BusinessException(FileErrorCode.FILE_STORAGE_FAILED);
            }
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    storageService.deleteLegacySignature(original);
                }
            });
            return file.getId();
        });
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

package com.connect11.server.domain.file.service;

import com.connect11.server.domain.file.entity.FileType;
import com.connect11.server.domain.file.exception.FileErrorCode;
import com.connect11.server.global.exception.BusinessException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class FileStorageService {

    private final Path root;

    public FileStorageService(@Value("${app.files.storage-dir}") String storageDir) {
        this.root = Path.of(storageDir).toAbsolutePath().normalize();
    }

    public String store(FileType type, byte[] content) {
        String filename = UUID.randomUUID() + ".png";
        Path directory = directory(type);
        Path target = directory.resolve(filename);
        try {
            Files.createDirectories(directory);
            var stream = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW);
            try (stream) {
                stream.write(content);
            } catch (IOException exception) {
                // 쓰기가 중단되면 트랜잭션 콜백을 등록하기 전이므로 여기에서 정리한다.
                delete(type, filename);
                throw exception;
            }
            return filename;
        } catch (IOException exception) {
            throw new BusinessException(FileErrorCode.FILE_STORAGE_FAILED);
        }
    }

    public byte[] read(FileType type, String filename) throws IOException {
        return Files.readAllBytes(filePath(type, filename));
    }

    public void delete(FileType type, String filename) {
        try {
            Files.deleteIfExists(filePath(type, filename));
        } catch (IOException exception) {
            log.warn("롤백 파일 삭제 실패 type={} filename={}", type, filename, exception);
        }
    }

    private Path directory(FileType type) {
        return switch (type) {
            case ITEM_IMAGE -> root;
            case RENTAL_SIGNATURE -> root.resolve("signatures");
        };
    }

    private Path filePath(FileType type, String filename) throws IOException {
        if (filename == null || !filename.endsWith(".png")) {
            throw new IOException("Invalid stored filename");
        }
        try {
            UUID.fromString(filename.substring(0, filename.length() - 4));
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid stored filename", exception);
        }
        return directory(type).resolve(filename);
    }
}

package com.connect11.server.domain.file.service;

import com.connect11.server.domain.file.exception.FileErrorCode;
import com.connect11.server.global.exception.BusinessException;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class FileStorageService {

    private final Path root;

    public FileStorageService(@Value("${app.files.storage-dir}") String storageDir) {
        this.root = Path.of(storageDir).toAbsolutePath().normalize();
    }

    public String store(byte[] content) {
        String filename = UUID.randomUUID() + ".png";
        try {
            Files.createDirectories(root);
            Files.write(root.resolve(filename), content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return filename;
        } catch (IOException exception) {
            throw new BusinessException(FileErrorCode.FILE_STORAGE_FAILED);
        }
    }

    public byte[] read(String filename) throws IOException {
        return Files.readAllBytes(filePath(filename));
    }

    public void delete(String filename) {
        try {
            Files.deleteIfExists(filePath(filename));
        } catch (IOException ignored) {
            // Keep the original database failure; an orphaned UUID file can be cleaned up later.
        }
    }

    private Path filePath(String filename) throws IOException {
        if (filename == null || !filename.endsWith(".png")) {
            throw new IOException("Invalid stored filename");
        }
        try {
            UUID.fromString(filename.substring(0, filename.length() - 4));
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid stored filename", exception);
        }
        return root.resolve(filename);
    }
}

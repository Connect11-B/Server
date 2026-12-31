package com.connect11.server.domain.file.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "stored_files")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoredFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "file_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false, length = 20)
    private FileType type;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "storage_filename", nullable = false, unique = true, length = 40)
    private String storageFilename;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public static StoredFile create(FileType type, String originalFilename, String storageFilename, long sizeBytes) {
        StoredFile file = new StoredFile();
        file.type = type;
        file.originalFilename = originalFilename;
        file.storageFilename = storageFilename;
        file.contentType = type.getContentType();
        file.sizeBytes = sizeBytes;
        file.createdAt = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        return file;
    }

    public void replaceLegacySignature(String encryptedFilename, long encryptedSize) {
        if (!isLegacySignature() || !encryptedFilename.endsWith(FileType.RENTAL_SIGNATURE.getExtension())) {
            throw new IllegalStateException("기존 대여 서명만 암호화 파일로 교체할 수 있습니다.");
        }
        storageFilename = encryptedFilename;
        sizeBytes = encryptedSize;
    }

    public boolean isLegacySignature() {
        return type == FileType.RENTAL_SIGNATURE && storageFilename.endsWith(".png");
    }
}

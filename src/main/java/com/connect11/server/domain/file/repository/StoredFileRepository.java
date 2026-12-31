package com.connect11.server.domain.file.repository;

import com.connect11.server.domain.file.entity.FileType;
import com.connect11.server.domain.file.entity.StoredFile;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {

    Optional<StoredFile> findByIdAndType(long id, FileType type);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StoredFile> findFirstByTypeAndIdGreaterThanAndStorageFilenameEndingWithOrderByIdAsc(
            FileType type, long afterId, String extension);
}

package com.connect11.server.domain.file.repository;

import com.connect11.server.domain.file.entity.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {
}

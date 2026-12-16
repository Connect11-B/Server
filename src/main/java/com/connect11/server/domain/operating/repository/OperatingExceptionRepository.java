package com.connect11.server.domain.operating.repository;

import com.connect11.server.domain.operating.entity.OperatingException;
import com.connect11.server.domain.operating.entity.OperationType;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperatingExceptionRepository extends JpaRepository<OperatingException, Long> {
    List<OperatingException> findAllByOrderByExceptionDateAscOperationTypeAsc();
    boolean existsByExceptionDateAndOperationType(LocalDate exceptionDate, OperationType operationType);
}

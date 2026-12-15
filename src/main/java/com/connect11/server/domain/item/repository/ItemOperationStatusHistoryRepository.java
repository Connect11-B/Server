package com.connect11.server.domain.item.repository;

import com.connect11.server.domain.item.entity.ItemOperationStatusHistory;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemOperationStatusHistoryRepository extends JpaRepository<ItemOperationStatusHistory, Long> {

    long countByItem_Id(long itemId);

    Optional<ItemOperationStatusHistory> findFirstByItem_IdOrderByIdDesc(long itemId);
}

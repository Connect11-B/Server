package com.connect11.server.domain.item.repository;

import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ItemRepository extends JpaRepository<Item, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Item i where i.id = :itemId")
    Optional<Item> findByIdForUpdate(@Param("itemId") long itemId);

    boolean existsByAssetCode(String assetCode);

    boolean existsByCategory(String category);

    boolean existsByCategoryAndOperationStatusIn(String category, Set<ItemOperationStatus> statuses);

    @Query("""
            select i from Item i
            where i.operationStatus in :publicStatuses
              and (:cursor is null or i.id > :cursor)
              and (:category is null or i.category = :category)
              and (:operationStatus is null or i.operationStatus = :operationStatus)
              and (:query is null or lower(i.name) like lower(concat('%', :query, '%'))
                   or lower(i.assetCode) like lower(concat('%', :query, '%')))
            order by i.id
            """)
    List<Item> findPublicItems(
            @Param("publicStatuses") Set<ItemOperationStatus> publicStatuses,
            @Param("cursor") Long cursor,
            @Param("category") String category,
            @Param("operationStatus") ItemOperationStatus operationStatus,
            @Param("query") String query,
            Pageable pageable
    );
}

package com.connect11.server.domain.inquiry.repository;

import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InquiryRepository extends JpaRepository<Inquiry, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inquiry i where i.id = :id")
    Optional<Inquiry> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = """
            select i from Inquiry i
            where i.author.id = :authorId
              and (:status is null or i.status = :status)
            order by i.createdAt desc, i.id
            """,
            countQuery = """
            select count(i) from Inquiry i
            where i.author.id = :authorId
              and (:status is null or i.status = :status)
            """)
    Page<Inquiry> findMine(@Param("authorId") Long authorId,
                           @Param("status") InquiryStatus status,
                           Pageable pageable);

    @Query(value = """
            select i from Inquiry i
            join fetch i.author
            join fetch i.item
            where (:status is null or i.status = :status)
              and (:category is null or i.item.category = :category)
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt < :to)
            order by case when i.status = com.connect11.server.domain.inquiry.entity.InquiryStatus.OPEN then 0 else 1 end,
                     i.updatedAt desc, i.id
            """,
            countQuery = """
            select count(i) from Inquiry i
            where (:status is null or i.status = :status)
              and (:category is null or i.item.category = :category)
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt < :to)
            """)
    Page<Inquiry> search(@Param("status") InquiryStatus status,
                         @Param("category") String category,
                         @Param("from") LocalDateTime from,
                         @Param("to") LocalDateTime to,
                         Pageable pageable);
}

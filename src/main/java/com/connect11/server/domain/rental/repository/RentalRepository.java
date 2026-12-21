package com.connect11.server.domain.rental.repository;

import com.connect11.server.domain.rental.entity.Rental;
import com.connect11.server.domain.rental.entity.RentalStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RentalRepository extends JpaRepository<Rental, Long> {

    default boolean existsBlockingRentalOnDate(long itemId, LocalDate date,
                                                Set<RentalStatus> reservedStatuses, RentalStatus rentedStatus) {
        return existsBlockingRental(itemId, date, date, null, reservedStatuses, rentedStatus);
    }

    @Query("""
            select case when count(r) > 0 then true else false end
            from Rental r
            where r.item.id = :itemId
              and (:excludedId is null or r.id <> :excludedId)
              and (r.status = :rentedStatus
                   or (r.status in :reservedStatuses
                       and r.desiredPickupDate <= :endDate
                       and r.expectedReturnDate >= :startDate))
            """)
    boolean existsBlockingRental(@Param("itemId") long itemId,
                                 @Param("startDate") LocalDate startDate,
                                 @Param("endDate") LocalDate endDate,
                                 @Param("excludedId") Long excludedId,
                                 @Param("reservedStatuses") Set<RentalStatus> reservedStatuses,
                                 @Param("rentedStatus") RentalStatus rentedStatus);

    @Query("select r from Rental r where r.user.id = :userId and (:status is null or r.status = :status)")
    Page<Rental> findMine(@Param("userId") long userId, @Param("status") RentalStatus status, Pageable pageable);

    @Query("select r from Rental r where r.user.id is not null and (:status is null or r.status = :status)")
    Page<Rental> findApplications(@Param("status") RentalStatus status, Pageable pageable);

    Optional<Rental> findByIdAndUserId(long id, long userId);

    Optional<Rental> findByIdAndUserIsNotNull(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rental r where r.id = :id and r.user.id = :userId")
    Optional<Rental> lockMine(@Param("id") long id, @Param("userId") long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rental r where r.id = :id and r.user.id is not null")
    Optional<Rental> lockApplication(@Param("id") long id);
}

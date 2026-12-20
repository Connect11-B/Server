package com.connect11.server.domain.rental.repository;

import com.connect11.server.domain.rental.entity.Rental;
import com.connect11.server.domain.rental.entity.RentalStatus;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RentalRepository extends JpaRepository<Rental, Long> {

    @Query("""
            select case when count(r) > 0 then true else false end
            from Rental r
            where r.item.id = :itemId
              and (r.status = :rentedStatus
                   or (r.status in :reservedStatuses
                       and r.desiredPickupDate <= :date
                       and r.expectedReturnDate >= :date))
            """)
    boolean existsBlockingRentalOnDate(@Param("itemId") long itemId,
                                       @Param("date") LocalDate date,
                                       @Param("reservedStatuses") Set<RentalStatus> reservedStatuses,
                                       @Param("rentedStatus") RentalStatus rentedStatus);
}

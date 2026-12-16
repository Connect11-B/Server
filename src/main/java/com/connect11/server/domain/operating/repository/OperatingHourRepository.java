package com.connect11.server.domain.operating.repository;

import com.connect11.server.domain.operating.entity.OperatingHour;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperatingHourRepository extends JpaRepository<OperatingHour, Long> {
    List<OperatingHour> findByActiveTrueOrderByDayOfWeekAscOperationTypeAsc();
}

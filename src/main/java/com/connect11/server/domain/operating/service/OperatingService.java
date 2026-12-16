package com.connect11.server.domain.operating.service;

import com.connect11.server.domain.operating.dto.OperatingExceptionCreateRequest;
import com.connect11.server.domain.operating.dto.OperatingExceptionResponse;
import com.connect11.server.domain.operating.dto.OperatingExceptionsResponse;
import com.connect11.server.domain.operating.dto.OperatingHourEntryRequest;
import com.connect11.server.domain.operating.dto.OperatingHourResponse;
import com.connect11.server.domain.operating.dto.OperatingHoursRequest;
import com.connect11.server.domain.operating.dto.OperatingHoursResponse;
import com.connect11.server.domain.operating.entity.OperatingException;
import com.connect11.server.domain.operating.entity.OperatingHour;
import com.connect11.server.domain.operating.exception.OperatingErrorCode;
import com.connect11.server.domain.operating.repository.OperatingExceptionRepository;
import com.connect11.server.domain.operating.repository.OperatingHourRepository;
import com.connect11.server.global.exception.CustomException;
import com.connect11.server.global.exception.ErrorCode;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperatingService {

    private final OperatingHourRepository hourRepository;
    private final OperatingExceptionRepository exceptionRepository;

    public OperatingService(OperatingHourRepository hourRepository, OperatingExceptionRepository exceptionRepository) {
        this.hourRepository = hourRepository;
        this.exceptionRepository = exceptionRepository;
    }

    @Transactional(readOnly = true)
    public OperatingHoursResponse getHours() {
        return new OperatingHoursResponse(hourRepository.findByActiveTrueOrderByDayOfWeekAscOperationTypeAsc()
                .stream().map(OperatingHourResponse::from).toList());
    }

    @Transactional
    public OperatingHoursResponse upsertHours(OperatingHoursRequest request) {
        Set<String> keys = new HashSet<>();
        for (OperatingHourEntryRequest entry : request.hours()) {
            if (!keys.add(entry.dayOfWeek() + ":" + entry.operationType())) {
                throw new CustomException(ErrorCode.VALIDATION_ERROR);
            }
        }

        List<OperatingHour> saved = request.hours().stream().map(OperatingService::createHour).toList();
        hourRepository.deleteAllInBatch();
        return new OperatingHoursResponse(hourRepository.saveAll(saved).stream().map(OperatingHourResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public OperatingExceptionsResponse getExceptions() {
        return new OperatingExceptionsResponse(exceptionRepository.findAllByOrderByExceptionDateAscOperationTypeAsc()
                .stream().map(OperatingExceptionResponse::from).toList());
    }

    @Transactional
    public OperatingExceptionResponse createException(OperatingExceptionCreateRequest request) {
        if (exceptionRepository.existsByExceptionDateAndOperationType(request.exceptionDate(), request.operationType())) {
            throw new CustomException(OperatingErrorCode.OPERATING_EXCEPTION_DUPLICATE);
        }
        OperatingException exception = OperatingException.create(request.exceptionDate(), request.operationType(),
                request.isClosed(), parseTime(request.startTime()), parseTime(request.endTime()),
                request.location(), request.reason());
        try {
            return OperatingExceptionResponse.from(exceptionRepository.saveAndFlush(exception));
        } catch (DataIntegrityViolationException ex) {
            throw new CustomException(OperatingErrorCode.OPERATING_EXCEPTION_DUPLICATE);
        }
    }

    private static OperatingHour createHour(OperatingHourEntryRequest request) {
        return OperatingHour.create(request.dayOfWeek(), request.operationType(), LocalTime.parse(request.startTime()),
                LocalTime.parse(request.endTime()), request.location(), request.isActive());
    }

    private static LocalTime parseTime(String value) {
        return value == null ? null : LocalTime.parse(value);
    }
}

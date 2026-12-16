package com.connect11.server.domain.operating.dto;

import com.connect11.server.domain.operating.entity.OperationType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record OperatingExceptionCreateRequest(
        @NotNull LocalDate exceptionDate,
        @NotNull OperationType operationType,
        @NotNull Boolean isClosed,
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d") String startTime,
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d") String endTime,
        @Size(max = 255) String location,
        @Size(max = 500) String reason
) {
    @AssertTrue(message = "휴무는 운영 시간 정보를 가질 수 없고, 예외 운영은 시간과 장소가 모두 필요합니다.")
    public boolean hasValidScheduleFields() {
        if (isClosed == null) return true;
        if (isClosed) return startTime == null && endTime == null && location == null;
        return startTime != null && endTime != null && location != null && !location.isBlank()
                && startTime.compareTo(endTime) < 0;
    }
}

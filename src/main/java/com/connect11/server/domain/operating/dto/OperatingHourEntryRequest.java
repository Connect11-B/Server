package com.connect11.server.domain.operating.dto;

import com.connect11.server.domain.operating.entity.OperationType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OperatingHourEntryRequest(
        @NotNull @Min(1) @Max(7) Integer dayOfWeek,
        @NotNull OperationType operationType,
        @NotBlank @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d") String startTime,
        @NotBlank @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d") String endTime,
        @NotBlank @Size(max = 255) String location,
        @NotNull Boolean isActive
) {
    @AssertTrue(message = "종료 시간은 시작 시간보다 늦어야 합니다.")
    public boolean hasValidTimeRange() {
        return startTime == null || endTime == null || !startTime.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")
                || !endTime.matches("(?:[01]\\d|2[0-3]):[0-5]\\d") || startTime.compareTo(endTime) < 0;
    }
}

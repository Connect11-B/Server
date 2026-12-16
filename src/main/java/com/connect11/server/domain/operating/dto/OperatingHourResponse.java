package com.connect11.server.domain.operating.dto;

import com.connect11.server.domain.operating.entity.OperatingHour;
import java.time.format.DateTimeFormatter;

public record OperatingHourResponse(int dayOfWeek, String operationType, String startTime, String endTime,
                                    String location, boolean isActive) {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    public static OperatingHourResponse from(OperatingHour hour) {
        return new OperatingHourResponse(hour.getDayOfWeek(), hour.getOperationType().name(),
                hour.getStartTime().format(TIME_FORMAT), hour.getEndTime().format(TIME_FORMAT),
                hour.getLocation(), hour.isActive());
    }
}

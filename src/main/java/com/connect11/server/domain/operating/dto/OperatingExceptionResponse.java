package com.connect11.server.domain.operating.dto;

import com.connect11.server.domain.operating.entity.OperatingException;
import java.time.format.DateTimeFormatter;

public record OperatingExceptionResponse(String exceptionDate, String operationType, boolean isClosed,
                                         String startTime, String endTime, String location, String reason) {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    public static OperatingExceptionResponse from(OperatingException exception) {
        return new OperatingExceptionResponse(exception.getExceptionDate().toString(),
                exception.getOperationType().name(), exception.isClosed(),
                exception.getStartTime() == null ? null : exception.getStartTime().format(TIME_FORMAT),
                exception.getEndTime() == null ? null : exception.getEndTime().format(TIME_FORMAT),
                exception.getLocation(), exception.getReason());
    }
}

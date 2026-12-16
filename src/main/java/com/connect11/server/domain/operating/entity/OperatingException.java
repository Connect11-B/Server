package com.connect11.server.domain.operating.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "operating_exceptions", uniqueConstraints = @UniqueConstraint(
        name = "uk_operating_exceptions_date_type", columnNames = {"exception_date", "operation_type"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OperatingException {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "operating_exception_id")
    private Long id;

    @Column(name = "exception_date", nullable = false)
    private LocalDate exceptionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 20)
    private OperationType operationType;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(length = 255)
    private String location;

    @Column(length = 500)
    private String reason;

    public static OperatingException create(LocalDate exceptionDate, OperationType operationType, boolean closed,
                                            LocalTime startTime, LocalTime endTime, String location, String reason) {
        OperatingException exception = new OperatingException();
        exception.exceptionDate = exceptionDate;
        exception.operationType = operationType;
        exception.closed = closed;
        exception.startTime = startTime;
        exception.endTime = endTime;
        exception.location = location;
        exception.reason = reason;
        return exception;
    }
}

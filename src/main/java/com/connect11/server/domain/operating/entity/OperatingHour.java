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
import java.time.LocalTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "operating_hours", uniqueConstraints = @UniqueConstraint(
        name = "uk_operating_hours_day_type", columnNames = {"day_of_week", "operation_type"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OperatingHour {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "operating_hour_id")
    private Long id;

    @Column(name = "day_of_week", nullable = false)
    private int dayOfWeek;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 20)
    private OperationType operationType;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(nullable = false, length = 255)
    private String location;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    public static OperatingHour create(int dayOfWeek, OperationType operationType, LocalTime startTime,
                                       LocalTime endTime, String location, boolean active) {
        OperatingHour hour = new OperatingHour();
        hour.update(dayOfWeek, operationType, startTime, endTime, location, active);
        return hour;
    }

    public void update(int dayOfWeek, OperationType operationType, LocalTime startTime, LocalTime endTime,
                       String location, boolean active) {
        this.dayOfWeek = dayOfWeek;
        this.operationType = operationType;
        this.startTime = startTime;
        this.endTime = endTime;
        this.location = location;
        this.active = active;
    }
}

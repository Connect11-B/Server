package com.connect11.server.domain.operating.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record OperatingHoursRequest(@NotEmpty List<@Valid OperatingHourEntryRequest> hours) {
}

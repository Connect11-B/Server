package com.connect11.server.domain.item.dto;

import com.connect11.server.domain.item.entity.ItemOperationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ItemOperationStatusUpdateRequest(
        @NotNull ItemOperationStatus operationStatus,
        @NotBlank @Size(max = 500) String reason
) {
}

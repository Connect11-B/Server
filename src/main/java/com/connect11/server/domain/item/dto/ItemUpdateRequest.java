package com.connect11.server.domain.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ItemUpdateRequest(
        @NotBlank @Size(min = 1, max = 100) String name,
        @Size(max = 2000) String description,
        @NotBlank @Size(min = 1, max = 255) String storageLocation,
        @Size(max = 2048) String imageUrl
) {
}

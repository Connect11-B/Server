package com.connect11.server.domain.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ItemCreateRequest(
        @NotBlank @Size(max = 255) String assetCode,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 255) String category,
        @Size(max = 2000) String description,
        @NotBlank @Size(max = 255) String storageLocation,
        @Size(max = 2048) String imageUrl
) {
}

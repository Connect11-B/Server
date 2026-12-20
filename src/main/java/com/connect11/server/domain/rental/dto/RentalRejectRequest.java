package com.connect11.server.domain.rental.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RentalRejectRequest(@NotBlank @Size(max = 500) String reason) {
}

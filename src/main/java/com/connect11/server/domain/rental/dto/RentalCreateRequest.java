package com.connect11.server.domain.rental.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

public record RentalCreateRequest(
        @NotNull @Positive Long itemId,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desiredPickupDate,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expectedReturnDate,
        @NotBlank @Size(max = 500) String purpose,
        @Schema(type = "string", format = "binary", requiredMode = Schema.RequiredMode.REQUIRED,
                description = "신청자 본인의 손서명 PNG (최대 1 MiB, 가로·세로 각 2048px 이하)")
        MultipartFile signature
) {
}

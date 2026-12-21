package com.connect11.server.domain.rental.controller;

import com.connect11.server.domain.rental.dto.RentalPageResponse;
import com.connect11.server.domain.rental.dto.RentalRejectRequest;
import com.connect11.server.domain.rental.dto.RentalResponse;
import com.connect11.server.domain.rental.entity.RentalStatus;
import com.connect11.server.domain.rental.service.RentalService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/v1/admin/rentals")
@RequiredArgsConstructor
public class AdminRentalController {

    private final RentalService rentalService;

    @GetMapping
    public ResponseEntity<ApiResponse<RentalPageResponse>> list(
            @RequestParam(required = false) RentalStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                ApiResponse.ok(ApiSpec.ADMIN_RENTAL_LIST, rentalService.applications(status, page, size)));
    }

    @GetMapping("/{rentalId}")
    public ResponseEntity<ApiResponse<RentalResponse>> detail(@PathVariable long rentalId) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.ADMIN_RENTAL_DETAIL, rentalService.detail(rentalId)));
    }

    @PostMapping("/{rentalId}/approve")
    public ResponseEntity<ApiResponse<RentalResponse>> approve(@PathVariable long rentalId) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.RENTAL_APPROVE, rentalService.approve(rentalId)));
    }

    @PostMapping("/{rentalId}/reject")
    public ResponseEntity<ApiResponse<RentalResponse>> reject(
            @PathVariable long rentalId,
            @Valid @RequestBody RentalRejectRequest request) {
        return ResponseEntity.ok(
                ApiResponse.ok(ApiSpec.RENTAL_REJECT, rentalService.reject(rentalId, request.reason())));
    }

    @PostMapping("/{rentalId}/checkout")
    public ResponseEntity<ApiResponse<RentalResponse>> checkout(@PathVariable long rentalId) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.RENTAL_CHECKOUT, rentalService.checkout(rentalId)));
    }

    @PostMapping("/{rentalId}/return")
    public ResponseEntity<ApiResponse<RentalResponse>> confirmReturn(@PathVariable long rentalId) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.RENTAL_RETURN, rentalService.confirmReturn(rentalId)));
    }
}

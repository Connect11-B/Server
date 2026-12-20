package com.connect11.server.domain.rental.controller;

import com.connect11.server.domain.rental.dto.RentalCreateRequest;
import com.connect11.server.domain.rental.dto.RentalPageResponse;
import com.connect11.server.domain.rental.dto.RentalResponse;
import com.connect11.server.domain.rental.entity.RentalStatus;
import com.connect11.server.domain.rental.service.RentalService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import com.connect11.server.global.security.AuthUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/v1/rentals")
@RequiredArgsConstructor
public class RentalController {

    private final RentalService rentalService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201", description = "대여 신청 완료", useReturnTypeSchema = true)
    public ResponseEntity<ApiResponse<RentalResponse>> apply(
            @AuthenticationPrincipal AuthUser user,
            @Valid @ModelAttribute RentalCreateRequest request) {
        return ResponseEntity.status(ApiSpec.RENTAL_CREATE.getHttpStatus())
                .body(ApiResponse.ok(ApiSpec.RENTAL_CREATE, rentalService.apply(user.userId(), request)));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<RentalPageResponse>> mine(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) RentalStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                ApiResponse.ok(ApiSpec.RENTAL_LIST, rentalService.mine(user.userId(), status, page, size)));
    }

    @GetMapping("/me/{rentalId}")
    public ResponseEntity<ApiResponse<RentalResponse>> detail(
            @AuthenticationPrincipal AuthUser user,
            @PathVariable long rentalId) {
        return ResponseEntity.ok(
                ApiResponse.ok(ApiSpec.RENTAL_DETAIL, rentalService.myDetail(user.userId(), rentalId)));
    }

    @PostMapping("/{rentalId}/cancel")
    public ResponseEntity<ApiResponse<RentalResponse>> cancel(
            @AuthenticationPrincipal AuthUser user,
            @PathVariable long rentalId) {
        return ResponseEntity.ok(
                ApiResponse.ok(ApiSpec.RENTAL_CANCEL, rentalService.cancel(user.userId(), rentalId)));
    }

    @GetMapping(value = "/{rentalId}/signature", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> signature(@AuthenticationPrincipal AuthUser user, @PathVariable long rentalId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG)
                .body(rentalService.signature(user, rentalId));
    }
}

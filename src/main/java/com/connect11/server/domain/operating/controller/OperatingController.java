package com.connect11.server.domain.operating.controller;

import com.connect11.server.domain.operating.dto.OperatingExceptionCreateRequest;
import com.connect11.server.domain.operating.dto.OperatingExceptionResponse;
import com.connect11.server.domain.operating.dto.OperatingExceptionsResponse;
import com.connect11.server.domain.operating.dto.OperatingHoursRequest;
import com.connect11.server.domain.operating.dto.OperatingHoursResponse;
import com.connect11.server.domain.operating.service.OperatingService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class OperatingController {

    private final OperatingService operatingService;

    @GetMapping("/api/v1/operating/hours")
    public ApiResponse<OperatingHoursResponse> getHours() {
        return ApiResponse.ok(ApiSpec.OPERATING_HOURS_READ, operatingService.getHours());
    }

    @PutMapping("/api/v1/admin/operating/hours")
    public ApiResponse<OperatingHoursResponse> upsertHours(@Valid @RequestBody OperatingHoursRequest request) {
        return ApiResponse.ok(ApiSpec.OPERATING_HOURS_UPSERT, operatingService.upsertHours(request));
    }

    @GetMapping("/api/v1/operating/exceptions")
    public ApiResponse<OperatingExceptionsResponse> getExceptions() {
        return ApiResponse.ok(ApiSpec.OPERATING_EXCEPTION_READ, operatingService.getExceptions());
    }

    @PostMapping("/api/v1/admin/operating/exceptions")
    public ResponseEntity<ApiResponse<OperatingExceptionResponse>> createException(
            @Valid @RequestBody OperatingExceptionCreateRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.ok(ApiSpec.OPERATING_EXCEPTION_CREATE,
                operatingService.createException(request)));
    }
}

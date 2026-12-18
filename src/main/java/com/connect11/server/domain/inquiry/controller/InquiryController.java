package com.connect11.server.domain.inquiry.controller;

import com.connect11.server.domain.inquiry.dto.request.InquiryCreateRequest;
import com.connect11.server.domain.inquiry.dto.request.InquiryMessageCreateRequest;
import com.connect11.server.domain.inquiry.dto.request.InquiryStatusUpdateRequest;
import com.connect11.server.domain.inquiry.dto.response.InquiryDetailResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryMessageCreatedResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryPageResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryStatusResponse;
import com.connect11.server.domain.inquiry.dto.response.InquirySummaryResponse;
import com.connect11.server.domain.inquiry.service.InquiryService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import com.connect11.server.global.security.AuthUser;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inquiries")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryService inquiryService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<InquiryDetailResponse> create(@AuthenticationPrincipal AuthUser user,
                                                     @Valid @RequestBody InquiryCreateRequest request) {
        return ApiResponse.ok(ApiSpec.INQUIRY_CREATE, inquiryService.create(user.userId(), request));
    }

    @GetMapping("/me")
    public ApiResponse<InquiryPageResponse<InquirySummaryResponse>> findMine(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(ApiSpec.MY_INQUIRY_LIST, inquiryService.findMine(user.userId(), status, page, size));
    }

    @GetMapping("/{inquiryId}")
    public ApiResponse<InquiryDetailResponse> findDetail(@AuthenticationPrincipal AuthUser user,
                                                         @PathVariable UUID inquiryId) {
        return ApiResponse.ok(ApiSpec.INQUIRY_DETAIL, inquiryService.findDetail(user, inquiryId));
    }

    @PostMapping("/{inquiryId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<InquiryMessageCreatedResponse> addMessage(@AuthenticationPrincipal AuthUser user,
                                                                 @PathVariable UUID inquiryId,
                                                                 @RequestBody InquiryMessageCreateRequest request) {
        return ApiResponse.ok(ApiSpec.INQUIRY_MESSAGE_CREATE, inquiryService.addMessage(user, inquiryId, request));
    }

    @PatchMapping("/{inquiryId}/status")
    public ApiResponse<InquiryStatusResponse> changeStatus(@AuthenticationPrincipal AuthUser user,
                                                           @PathVariable UUID inquiryId,
                                                           @Valid @RequestBody InquiryStatusUpdateRequest request) {
        return ApiResponse.ok(ApiSpec.INQUIRY_STATUS_UPDATE, inquiryService.changeStatus(user, inquiryId, request));
    }
}

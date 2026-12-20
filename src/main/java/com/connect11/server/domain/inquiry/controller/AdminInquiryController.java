package com.connect11.server.domain.inquiry.controller;

import com.connect11.server.domain.inquiry.dto.response.AdminInquirySummaryResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryPageResponse;
import com.connect11.server.domain.inquiry.service.InquiryService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/inquiries")
@RequiredArgsConstructor
public class AdminInquiryController {

    private final InquiryService inquiryService;

    @GetMapping
    public ApiResponse<InquiryPageResponse<AdminInquirySummaryResponse>> search(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String itemCategory,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(ApiSpec.ADMIN_INQUIRY_LIST,
                inquiryService.search(status, itemCategory, from, to, page, size));
    }
}

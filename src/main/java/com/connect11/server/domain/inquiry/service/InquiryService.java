package com.connect11.server.domain.inquiry.service;

import com.connect11.server.domain.inquiry.dto.request.InquiryCreateRequest;
import com.connect11.server.domain.inquiry.dto.request.InquiryMessageCreateRequest;
import com.connect11.server.domain.inquiry.dto.request.InquiryStatusUpdateRequest;
import com.connect11.server.domain.inquiry.dto.response.AdminInquirySummaryResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryDetailResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryMessageCreatedResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryPageResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryStatusResponse;
import com.connect11.server.domain.inquiry.dto.response.InquirySummaryResponse;
import com.connect11.server.global.security.AuthUser;
import java.time.LocalDate;
import java.util.UUID;

public interface InquiryService {

    InquiryDetailResponse create(Long studentId, InquiryCreateRequest request);

    InquiryPageResponse<InquirySummaryResponse> findMine(Long studentId, String status, Integer page, Integer size);

    InquiryDetailResponse findDetail(AuthUser user, UUID inquiryId);

    InquiryPageResponse<AdminInquirySummaryResponse> search(String status, String itemCategory,
                                                            LocalDate from, LocalDate to,
                                                            Integer page, Integer size);

    InquiryMessageCreatedResponse addMessage(AuthUser user, UUID inquiryId, InquiryMessageCreateRequest request);

    InquiryStatusResponse changeStatus(AuthUser user, UUID inquiryId, InquiryStatusUpdateRequest request);
}

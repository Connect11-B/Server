package com.connect11.server.domain.inquiry.dto.request;

import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import jakarta.validation.constraints.NotNull;

public record InquiryStatusUpdateRequest(@NotNull InquiryStatus status) {
}

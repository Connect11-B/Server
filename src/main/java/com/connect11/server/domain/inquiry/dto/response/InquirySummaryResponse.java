package com.connect11.server.domain.inquiry.dto.response;

import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

public record InquirySummaryResponse(
        UUID inquiryId,
        Long itemId,
        String title,
        InquiryStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static InquirySummaryResponse from(Inquiry inquiry) {
        return new InquirySummaryResponse(inquiry.getId(), inquiry.getItem().getId(), inquiry.getTitle(),
                inquiry.getStatus(), InquiryTimes.toOffset(inquiry.getCreatedAt()),
                InquiryTimes.toOffset(inquiry.getUpdatedAt()));
    }
}

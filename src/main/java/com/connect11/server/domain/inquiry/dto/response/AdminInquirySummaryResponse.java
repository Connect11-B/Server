package com.connect11.server.domain.inquiry.dto.response;

import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

public record AdminInquirySummaryResponse(
        UUID inquiryId,
        Long itemId,
        String title,
        InquiryStatus status,
        String authorName,
        String studentNumber,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static AdminInquirySummaryResponse from(Inquiry inquiry) {
        return new AdminInquirySummaryResponse(inquiry.getId(), inquiry.getItem().getId(), inquiry.getTitle(),
                inquiry.getStatus(), inquiry.getAuthor().getName(), inquiry.getAuthor().getStudentNumber(),
                InquiryTimes.toOffset(inquiry.getCreatedAt()), InquiryTimes.toOffset(inquiry.getUpdatedAt()));
    }
}

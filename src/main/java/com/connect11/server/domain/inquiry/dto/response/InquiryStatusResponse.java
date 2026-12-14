package com.connect11.server.domain.inquiry.dto.response;

import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

public record InquiryStatusResponse(UUID inquiryId, InquiryStatus status, OffsetDateTime updatedAt) {

    public static InquiryStatusResponse from(Inquiry inquiry) {
        return new InquiryStatusResponse(inquiry.getId(), inquiry.getStatus(),
                InquiryTimes.toOffset(inquiry.getUpdatedAt()));
    }
}

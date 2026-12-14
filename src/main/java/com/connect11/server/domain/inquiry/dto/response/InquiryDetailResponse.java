package com.connect11.server.domain.inquiry.dto.response;

import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryMessage;
import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record InquiryDetailResponse(
        UUID inquiryId,
        Long itemId,
        Long rentalId,
        String title,
        InquiryStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<InquiryMessageResponse> messages) {

    public static InquiryDetailResponse of(Inquiry inquiry, List<InquiryMessage> messages) {
        return new InquiryDetailResponse(inquiry.getId(), inquiry.getItem().getId(), inquiry.getRentalId(),
                inquiry.getTitle(), inquiry.getStatus(),
                InquiryTimes.toOffset(inquiry.getCreatedAt()), InquiryTimes.toOffset(inquiry.getUpdatedAt()),
                messages.stream().map(InquiryMessageResponse::from).toList());
    }
}

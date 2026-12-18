package com.connect11.server.domain.inquiry.dto.response;

import com.connect11.server.domain.inquiry.entity.InquiryMessage;
import java.time.OffsetDateTime;
import java.util.UUID;

public record InquiryMessageCreatedResponse(
        UUID inquiryId, Long messageId, Long senderId, String content, OffsetDateTime createdAt) {

    public static InquiryMessageCreatedResponse from(InquiryMessage message) {
        return new InquiryMessageCreatedResponse(message.getInquiry().getId(), message.getId(),
                message.getSender().getId(), message.getContent(), InquiryTimes.toOffset(message.getCreatedAt()));
    }
}

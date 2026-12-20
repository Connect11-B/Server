package com.connect11.server.domain.inquiry.dto.response;

import com.connect11.server.domain.inquiry.entity.InquiryMessage;
import java.time.OffsetDateTime;

public record InquiryMessageResponse(Long messageId, Long senderId, String content, OffsetDateTime createdAt) {

    public static InquiryMessageResponse from(InquiryMessage message) {
        return new InquiryMessageResponse(message.getId(), message.getSender().getId(), message.getContent(),
                InquiryTimes.toOffset(message.getCreatedAt()));
    }
}

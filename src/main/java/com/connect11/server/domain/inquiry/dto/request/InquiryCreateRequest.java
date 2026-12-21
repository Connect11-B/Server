package com.connect11.server.domain.inquiry.dto.request;

import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryMessage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record InquiryCreateRequest(
        @NotNull @Positive Long itemId,
        Long rentalId,
        @Size(max = Inquiry.TITLE_MAX_LENGTH) String title,
        @NotBlank @Size(max = InquiryMessage.CONTENT_MAX_LENGTH) String content) {
}

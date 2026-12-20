package com.connect11.server.domain.inquiry.dto.response;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record InquiryPageResponse<T>(List<T> items, int page, int size, long totalElements) {

    public static <E, T> InquiryPageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new InquiryPageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }
}

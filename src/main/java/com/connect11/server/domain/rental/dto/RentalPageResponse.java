package com.connect11.server.domain.rental.dto;

import com.connect11.server.domain.rental.entity.Rental;
import java.util.List;
import org.springframework.data.domain.Page;

public record RentalPageResponse(List<RentalResponse> items, int page, int size, long totalElements) {
    public static RentalPageResponse from(Page<Rental> page) {
        return new RentalPageResponse(page.map(RentalResponse::from).getContent(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }
}

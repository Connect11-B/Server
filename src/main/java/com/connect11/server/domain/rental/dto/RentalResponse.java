package com.connect11.server.domain.rental.dto;

import com.connect11.server.domain.rental.entity.Rental;
import com.connect11.server.domain.rental.entity.RentalStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record RentalResponse(
        Long rentalId, Long itemId, String itemName, String assetCode,
        String applicantName, String studentNumber, String purpose,
        LocalDate desiredPickupDate, LocalDate expectedReturnDate, RentalStatus status,
        LocalDateTime createdAt, LocalDateTime actualCheckoutAt, LocalDateTime actualReturnAt,
        String rejectionReason
) {
    public static RentalResponse from(Rental rental) {
        return new RentalResponse(rental.getId(), rental.getItem().getId(), rental.getItemName(), rental.getAssetCode(),
                rental.getApplicantName(), rental.getStudentNumber(), rental.getPurpose(),
                rental.getDesiredPickupDate(), rental.getExpectedReturnDate(), rental.getStatus(),
                rental.getCreatedAt(), rental.getActualCheckoutAt(), rental.getActualReturnAt(),
                rental.getRejectionReason());
    }
}

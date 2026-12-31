package com.connect11.server.domain.rental.entity;

import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.rental.exception.RentalErrorCode;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.global.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "rentals")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Rental {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rental_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private Item item;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "signature_file_id", nullable = false, unique = true, updatable = false)
    private Long signatureFileId;

    @Column(name = "application_file_id", unique = true, updatable = false)
    private Long applicationFileId;

    // 가입 정보와 물품명이 변경되어도 서명 당시 신청 내용을 유지한다.
    @Column(name = "applicant_name", nullable = false, updatable = false, length = 50)
    private String applicantName;

    @Column(name = "student_number", updatable = false, length = 20)
    private String studentNumber;

    @Column(name = "item_name", nullable = false, updatable = false)
    private String itemName;

    @Column(name = "asset_code", nullable = false, updatable = false)
    private String assetCode;

    @Column(nullable = false, updatable = false, length = 500)
    private String purpose;

    @Column(name = "desired_pickup_date", nullable = false, updatable = false)
    private LocalDate desiredPickupDate;

    @Column(name = "expected_return_date", nullable = false, updatable = false)
    private LocalDate expectedReturnDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RentalStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "actual_checkout_at")
    private LocalDateTime actualCheckoutAt;

    @Column(name = "actual_return_at")
    private LocalDateTime actualReturnAt;

    public static Rental apply(User applicant, Item item, String purpose, LocalDate pickup,
                               LocalDate due, LocalDateTime submittedAt) {
        if (pickup.isBefore(submittedAt.toLocalDate()) || !due.isAfter(pickup)) {
            throw new BusinessException(RentalErrorCode.INVALID_RENTAL_PERIOD);
        }
        Rental rental = new Rental();
        rental.user = applicant;
        rental.applicantName = applicant.getName();
        rental.studentNumber = applicant.getStudentNumber();
        rental.item = item;
        rental.itemName = item.getName();
        rental.assetCode = item.getAssetCode();
        rental.purpose = purpose.strip();
        rental.desiredPickupDate = pickup;
        rental.expectedReturnDate = due;
        rental.createdAt = submittedAt;
        rental.status = RentalStatus.PENDING;
        return rental;
    }

    public void attachSignedApplication(long signatureFileId, long applicationFileId) {
        if (this.signatureFileId != null || id != null) {
            throw new BusinessException(RentalErrorCode.RENTAL_STATUS_CONFLICT);
        }
        this.signatureFileId = signatureFileId;
        this.applicationFileId = applicationFileId;
    }

    public void cancel() {
        requireStatus(RentalStatus.PENDING);
        status = RentalStatus.CANCELLED;
    }

    public void reject(String reason) {
        requireStatus(RentalStatus.PENDING);
        rejectionReason = reason.strip();
        status = RentalStatus.REJECTED;
    }

    public void approve(LocalDate today) {
        requireStatus(RentalStatus.PENDING);
        if (today.isAfter(expectedReturnDate)) {
            throw new BusinessException(RentalErrorCode.RENTAL_DATE_CONFLICT);
        }
        status = RentalStatus.APPROVED;
    }

    public void checkout(LocalDateTime now) {
        requireStatus(RentalStatus.APPROVED);
        if (now.toLocalDate().isBefore(desiredPickupDate) || now.toLocalDate().isAfter(expectedReturnDate)) {
            throw new BusinessException(RentalErrorCode.RENTAL_DATE_CONFLICT);
        }
        actualCheckoutAt = now;
        status = RentalStatus.RENTED;
    }

    public void confirmReturn(LocalDateTime now) {
        requireStatus(RentalStatus.RENTED);
        actualReturnAt = now;
        status = RentalStatus.RETURNED;
    }

    private void requireStatus(RentalStatus expected) {
        if (status != expected) {
            throw new BusinessException(RentalErrorCode.RENTAL_STATUS_CONFLICT);
        }
    }
}

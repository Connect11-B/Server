package com.connect11.server.domain.inquiry.entity;

import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "inquiries")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inquiry {

    public static final int TITLE_MAX_LENGTH = 200;

    @Id
    @Column(name = "inquiry_id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @Column(name = "rental_id")
    private Long rentalId;

    @Column(length = TITLE_MAX_LENGTH)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InquiryStatus status;

    @Column(name = "created_at", nullable = false, updatable = false, precision = 6)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, precision = 6)
    private LocalDateTime updatedAt;

    public static Inquiry open(User author, Item item, String title, LocalDateTime now) {
        Inquiry inquiry = new Inquiry();
        inquiry.id = UUID.randomUUID();
        inquiry.author = author;
        inquiry.item = item;
        inquiry.title = title;
        inquiry.status = InquiryStatus.OPEN;
        inquiry.createdAt = now;
        inquiry.updatedAt = now;
        return inquiry;
    }

    public boolean isAuthoredBy(Long userId) {
        return author.getId().equals(userId);
    }

    public boolean isClosed() {
        return status == InquiryStatus.CLOSED;
    }

    public void changeStatus(InquiryStatus status, LocalDateTime now) {
        this.status = status;
        this.updatedAt = now;
    }

    public void touch(LocalDateTime now) {
        this.updatedAt = now;
    }
}

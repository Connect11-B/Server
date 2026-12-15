package com.connect11.server.domain.item.entity;

import com.connect11.server.domain.user.entity.User;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "item_operation_status_histories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemOperationStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by", nullable = false)
    private User changedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 20)
    private ItemOperationStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private ItemOperationStatus newStatus;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    public static ItemOperationStatusHistory create(Item item, User changedBy, ItemOperationStatus previousStatus,
                                                    ItemOperationStatus newStatus, String reason) {
        ItemOperationStatusHistory history = new ItemOperationStatusHistory();
        history.item = item;
        history.changedBy = changedBy;
        history.previousStatus = previousStatus;
        history.newStatus = newStatus;
        history.reason = reason;
        history.changedAt = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        return history;
    }
}

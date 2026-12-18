package com.connect11.server.domain.item.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Long id;

    @Column(name = "asset_code", nullable = false, unique = true)
    private String assetCode;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String category;

    @Column(length = 2000)
    private String description;

    @Column(name = "storage_location")
    private String storageLocation;

    @Column(name = "image_url", length = 2048)
    private String imageUrl;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_status", nullable = false)
    private ItemOperationStatus operationStatus;

    public static Item create(String assetCode, String name, String category, String description,
                              String storageLocation, String imageUrl) {
        Item item = new Item();
        item.assetCode = assetCode;
        item.name = name;
        item.category = category;
        item.description = description;
        item.storageLocation = storageLocation;
        item.imageUrl = imageUrl;
        item.operationStatus = ItemOperationStatus.ACTIVE;
        item.updatedAt = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        return item;
    }

    public void update(String name, String description, String storageLocation, String imageUrl) {
        if (name != null) this.name = name;
        if (description != null) this.description = description;
        if (storageLocation != null) this.storageLocation = storageLocation;
        if (imageUrl != null) this.imageUrl = imageUrl;
        this.updatedAt = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
    }

    public void changeOperationStatus(ItemOperationStatus operationStatus) {
        this.operationStatus = operationStatus;
        this.updatedAt = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
    }
}

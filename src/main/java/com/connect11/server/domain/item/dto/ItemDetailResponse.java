package com.connect11.server.domain.item.dto;

import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;

public record ItemDetailResponse(
        Long itemId,
        String assetCode,
        String name,
        String category,
        String description,
        String imageUrl,
        String storageLocation,
        ItemOperationStatus operationStatus,
        boolean isRentable
) {
    public static ItemDetailResponse from(Item item, boolean isRentable) {
        return new ItemDetailResponse(item.getId(), item.getAssetCode(), item.getName(), item.getCategory(),
                item.getDescription(), item.getImageUrl(), item.getStorageLocation(), item.getOperationStatus(),
                isRentable);
    }
}

package com.connect11.server.domain.item.dto;

import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;

public record ItemSummary(
        Long itemId,
        String assetCode,
        String name,
        String category,
        ItemOperationStatus operationStatus
) {
    public static ItemSummary from(Item item) {
        return new ItemSummary(item.getId(), item.getAssetCode(), item.getName(), item.getCategory(),
                item.getOperationStatus());
    }
}

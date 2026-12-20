package com.connect11.server.domain.item.dto;

import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;

public record ItemCreatedResponse(Long itemId, String assetCode, String name, String category,
                                  ItemOperationStatus operationStatus) {
    public static ItemCreatedResponse from(Item item) {
        return new ItemCreatedResponse(item.getId(), item.getAssetCode(), item.getName(), item.getCategory(),
                item.getOperationStatus());
    }
}

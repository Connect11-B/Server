package com.connect11.server.domain.item.dto;

import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public record ItemStatusUpdatedResponse(Long itemId, ItemOperationStatus previousStatus,
                                        ItemOperationStatus operationStatus, String reason,
                                        OffsetDateTime updatedAt) {
    public static ItemStatusUpdatedResponse from(Item item, ItemOperationStatus previousStatus, String reason) {
        return new ItemStatusUpdatedResponse(item.getId(), previousStatus, item.getOperationStatus(), reason,
                item.getUpdatedAt().atZone(ZoneId.of("Asia/Seoul")).toOffsetDateTime());
    }
}

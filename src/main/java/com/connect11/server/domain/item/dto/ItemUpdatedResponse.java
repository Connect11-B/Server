package com.connect11.server.domain.item.dto;

import com.connect11.server.domain.item.entity.Item;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public record ItemUpdatedResponse(Long itemId, String name, OffsetDateTime updatedAt) {
    public static ItemUpdatedResponse from(Item item) {
        return new ItemUpdatedResponse(item.getId(), item.getName(),
                item.getUpdatedAt().atZone(ZoneId.of("Asia/Seoul")).toOffsetDateTime());
    }
}

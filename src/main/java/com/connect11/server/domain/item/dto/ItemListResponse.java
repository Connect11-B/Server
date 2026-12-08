package com.connect11.server.domain.item.dto;

import java.util.List;

public record ItemListResponse(List<ItemSummary> items, String nextCursor) {
}

package com.connect11.server.domain.item.controller;

import com.connect11.server.domain.item.dto.ItemDetailResponse;
import com.connect11.server.domain.item.dto.ItemListResponse;
import com.connect11.server.domain.item.service.ItemService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

    @GetMapping
    public ApiResponse<ItemListResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String operationStatus,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String cursor
    ) {
        return ApiResponse.ok(ApiSpec.ITEM_LIST,
                itemService.findPublicItems(query, category, operationStatus, pageSize, cursor));
    }

    @GetMapping("/{itemId}")
    public ResponseEntity<ApiResponse<ItemDetailResponse>> detail(@PathVariable long itemId) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.ITEM_DETAIL, itemService.findPublicItem(itemId)));
    }
}

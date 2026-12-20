package com.connect11.server.domain.item.controller;

import com.connect11.server.domain.item.dto.ItemCreateRequest;
import com.connect11.server.domain.item.dto.ItemCreatedResponse;
import com.connect11.server.domain.item.dto.ItemListResponse;
import com.connect11.server.domain.item.dto.ItemOperationStatusUpdateRequest;
import com.connect11.server.domain.item.dto.ItemStatusUpdatedResponse;
import com.connect11.server.domain.item.dto.ItemUpdateRequest;
import com.connect11.server.domain.item.dto.ItemUpdatedResponse;
import com.connect11.server.domain.item.service.ItemService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import com.connect11.server.global.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/items")
@RequiredArgsConstructor
public class AdminItemController {

    private final ItemService itemService;

    @GetMapping
    public ResponseEntity<ApiResponse<ItemListResponse>> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String operationStatus,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String cursor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.ADMIN_ITEM_LIST,
                itemService.findAdminItems(query, category, operationStatus, pageSize, cursor)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ItemCreatedResponse>> create(@Valid @RequestBody ItemCreateRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.ok(ApiSpec.ITEM_CREATE, itemService.create(request)));
    }

    @PatchMapping("/{itemId}")
    public ResponseEntity<ApiResponse<ItemUpdatedResponse>> update(@PathVariable long itemId,
                                                                    @Valid @RequestBody ItemUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.ITEM_UPDATE, itemService.update(itemId, request)));
    }

    @PatchMapping("/{itemId}/status")
    public ResponseEntity<ApiResponse<ItemStatusUpdatedResponse>> changeStatus(
            @PathVariable long itemId,
            @Valid @RequestBody ItemOperationStatusUpdateRequest request,
            @AuthenticationPrincipal AuthUser authUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(ApiSpec.ITEM_STATUS_UPDATE,
                itemService.changeStatus(itemId, request, authUser)));
    }
}

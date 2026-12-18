package com.connect11.server.domain.item.service;

import com.connect11.server.domain.item.dto.ItemCreateRequest;
import com.connect11.server.domain.item.dto.ItemCreatedResponse;
import com.connect11.server.domain.item.dto.ItemDetailResponse;
import com.connect11.server.domain.item.dto.ItemListResponse;
import com.connect11.server.domain.item.dto.ItemSummary;
import com.connect11.server.domain.item.dto.ItemUpdateRequest;
import com.connect11.server.domain.item.dto.ItemUpdatedResponse;
import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;
import com.connect11.server.domain.item.exception.ItemErrorCode;
import com.connect11.server.domain.item.repository.ItemRepository;
import com.connect11.server.global.exception.BusinessException;
import com.connect11.server.global.exception.ErrorCode;
import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemService {

    /** • 비즈니스 규칙: ACTIVE 상태 물품만 공개 목록에 포함합니다. */
    private static final Set<ItemOperationStatus> PUBLIC_STATUSES =
            Set.of(ItemOperationStatus.ACTIVE);
    private final ItemRepository itemRepository;

    /** • 기술 처리: pageSize보다 한 건 더 조회해 다음 페이지 존재 여부를 판별합니다. */
    public ItemListResponse findPublicItems(String query, String category, String status, Integer pageSize,
                                            String cursor) {
        return findItems(query, category, status, pageSize, cursor, PUBLIC_STATUSES, true);
    }

    public ItemListResponse findAdminItems(String query, String category, String status, Integer pageSize,
                                           String cursor) {
        return findItems(query, category, status, pageSize, cursor,
                EnumSet.allOf(ItemOperationStatus.class), false);
    }

    private ItemListResponse findItems(String query, String category, String status, Integer pageSize, String cursor,
                                       Set<ItemOperationStatus> statuses, boolean publicCategoriesOnly) {
        String normalizedQuery = query == null ? null : query.trim();
        if (normalizedQuery != null && normalizedQuery.codePointCount(0, normalizedQuery.length()) > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        }
        if (pageSize != null && (pageSize < 1 || pageSize > 100)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        }
        ItemOperationStatus operationStatus = parseStatus(status);
        boolean categoryExists = category == null || (publicCategoriesOnly
                ? itemRepository.existsByCategoryAndOperationStatusIn(category, statuses)
                : itemRepository.existsByCategory(category));
        if (!categoryExists) {
            throw new BusinessException(ItemErrorCode.INVALID_FILTER);
        }
        Long cursorId = decodeCursor(cursor);
        int size = pageSize == null ? 20 : pageSize;
        List<Item> results = itemRepository.findItems(statuses, cursorId, category, operationStatus,
                normalizedQuery == null || normalizedQuery.isEmpty() ? null : normalizedQuery,
                PageRequest.of(0, size + 1));
        boolean hasNext = results.size() > size;
        List<Item> page = hasNext ? results.subList(0, size) : results;
        String nextCursor = hasNext ? encodeCursor(page.getLast().getId()) : null;
        return new ItemListResponse(page.stream().map(ItemSummary::from).toList(), nextCursor);
    }

    @Transactional
    public ItemCreatedResponse create(ItemCreateRequest request) {
        // shortcut: category registration is inferred from existing items because there is no category table; add one for standalone category management.
        if (!itemRepository.existsByCategory(request.category())) {
            throw new BusinessException(ItemErrorCode.INVALID_CATEGORY);
        }
        if (itemRepository.existsByAssetCode(request.assetCode())) {
            throw new BusinessException(ItemErrorCode.ASSET_CODE_DUPLICATE);
        }
        Item item = Item.create(request.assetCode(), request.name(), request.category(), request.description(),
                request.storageLocation(), request.imageUrl());
        try {
            return ItemCreatedResponse.from(itemRepository.saveAndFlush(item));
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessException(ItemErrorCode.ASSET_CODE_DUPLICATE);
        }
    }

    @Transactional
    public ItemUpdatedResponse update(long itemId, ItemUpdateRequest request) {
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BusinessException(ItemErrorCode.ITEM_NOT_FOUND));
        item.update(request.name(), request.description(), request.storageLocation(), request.imageUrl());
        return ItemUpdatedResponse.from(item);
    }

    public ItemDetailResponse findPublicItem(long itemId) {
        Item item = itemRepository.findById(itemId)
                .filter(candidate -> candidate.getOperationStatus() == ItemOperationStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(ItemErrorCode.ITEM_NOT_FOUND));
        return ItemDetailResponse.from(item);
    }

    private static ItemOperationStatus parseStatus(String status) {
        if (status == null) {
            return null;
        }
        try {
            return ItemOperationStatus.valueOf(status);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ItemErrorCode.INVALID_FILTER);
        }
    }

    /** • 기술 처리: URL-safe Base64를 decode한 뒤 8-byte 양수 BIGINT인지 검증합니다. */
    private static Long decodeCursor(String cursor) {
        if (cursor == null) {
            return null;
        }
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(cursor);
            if (bytes.length != Long.BYTES) {
                throw new IllegalArgumentException();
            }
            long id = ByteBuffer.wrap(bytes).getLong();
            if (id < 1) {
                throw new IllegalArgumentException();
            }
            return id;
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ItemErrorCode.INVALID_CURSOR);
        }
    }

    /** • 기술 처리: BIGINT를 8-byte로 바꿔 padding 없는 URL-safe Base64로 인코딩합니다. */
    private static String encodeCursor(long id) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(ByteBuffer.allocate(Long.BYTES).putLong(id).array());
    }
}

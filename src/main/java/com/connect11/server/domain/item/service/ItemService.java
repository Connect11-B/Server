package com.connect11.server.domain.item.service;

import com.connect11.server.domain.item.dto.ItemCreateRequest;
import com.connect11.server.domain.item.dto.ItemCreatedResponse;
import com.connect11.server.domain.item.dto.ItemDetailResponse;
import com.connect11.server.domain.item.dto.ItemListResponse;
import com.connect11.server.domain.item.dto.ItemOperationStatusUpdateRequest;
import com.connect11.server.domain.item.dto.ItemStatusUpdatedResponse;
import com.connect11.server.domain.item.dto.ItemSummary;
import com.connect11.server.domain.item.dto.ItemUpdateRequest;
import com.connect11.server.domain.item.dto.ItemUpdatedResponse;
import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;
import com.connect11.server.domain.item.entity.ItemOperationStatusHistory;
import com.connect11.server.domain.item.exception.ItemErrorCode;
import com.connect11.server.domain.item.repository.ItemRepository;
import com.connect11.server.domain.item.repository.ItemOperationStatusHistoryRepository;
import com.connect11.server.domain.rental.entity.RentalStatus;
import com.connect11.server.domain.rental.repository.RentalRepository;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import com.connect11.server.global.exception.BusinessException;
import com.connect11.server.global.exception.ErrorCode;
import com.connect11.server.global.security.AuthUser;
import java.nio.ByteBuffer;
import java.time.LocalDate;
import java.time.ZoneId;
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
    private final CategoryService categoryService;
    private final ItemOperationStatusHistoryRepository statusHistoryRepository;
    private final RentalRepository rentalRepository;
    private final UserRepository userRepository;

    /** • 기술 처리: pageSize보다 한 건 더 조회해 다음 페이지 존재 여부를 판별합니다. */
    public ItemListResponse findPublicItems(String query, String category, String status, Integer pageSize,
                                            String cursor) {
        return findItems(query, category, status, pageSize, cursor, PUBLIC_STATUSES);
    }

    public ItemListResponse findAdminItems(String query, String category, String status, Integer pageSize,
                                           String cursor) {
        return findItems(query, category, status, pageSize, cursor,
                EnumSet.allOf(ItemOperationStatus.class));
    }

    private ItemListResponse findItems(String query, String category, String status, Integer pageSize, String cursor,
                                       Set<ItemOperationStatus> statuses) {
        String normalizedQuery = query == null ? null : query.trim();
        if (normalizedQuery != null && normalizedQuery.codePointCount(0, normalizedQuery.length()) > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        }
        if (pageSize != null && (pageSize < 1 || pageSize > 100)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        }
        ItemOperationStatus operationStatus = parseStatus(status);
        if (category != null && !categoryService.isRegistered(category)) {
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
        if (!categoryService.isRegistered(request.category())) {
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
        // 정보 수정이 다른 트랜잭션에서 변경한 운영 상태를 덮어쓰지 않도록 같은 행을 잠근다.
        Item item = itemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new BusinessException(ItemErrorCode.ITEM_NOT_FOUND));
        item.update(request.name(), request.description(), request.storageLocation(), request.imageUrl());
        return ItemUpdatedResponse.from(item);
    }

    @Transactional
    public ItemStatusUpdatedResponse changeStatus(long itemId, ItemOperationStatusUpdateRequest request,
                                                  AuthUser authUser) {
        Item item = itemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new BusinessException(ItemErrorCode.ITEM_NOT_FOUND));
        ItemOperationStatus previousStatus = item.getOperationStatus();
        if (!previousStatus.canTransitionTo(request.operationStatus())) {
            throw new BusinessException(ItemErrorCode.INVALID_STATUS_TRANSITION);
        }

        item.changeOperationStatus(request.operationStatus());
        User changedBy = userRepository.getReferenceById(authUser.userId());
        statusHistoryRepository.saveAndFlush(ItemOperationStatusHistory.create(item, changedBy, previousStatus,
                request.operationStatus(), request.reason()));
        return ItemStatusUpdatedResponse.from(item, previousStatus, request.reason());
    }

    public ItemDetailResponse findPublicItem(long itemId) {
        Item item = itemRepository.findById(itemId)
                .filter(candidate -> candidate.getOperationStatus() == ItemOperationStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(ItemErrorCode.ITEM_NOT_FOUND));
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        boolean isRentable = item.getOperationStatus() == ItemOperationStatus.ACTIVE
                && !rentalRepository.existsBlockingRentalOnDate(itemId, today,
                        Set.of(RentalStatus.PENDING, RentalStatus.APPROVED), RentalStatus.RENTED);
        return ItemDetailResponse.from(item, isRentable);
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

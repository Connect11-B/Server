package com.connect11.server.domain.inquiry.service.impl;

import com.connect11.server.domain.inquiry.dto.request.InquiryCreateRequest;
import com.connect11.server.domain.inquiry.dto.request.InquiryMessageCreateRequest;
import com.connect11.server.domain.inquiry.dto.request.InquiryStatusUpdateRequest;
import com.connect11.server.domain.inquiry.dto.response.AdminInquirySummaryResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryDetailResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryMessageCreatedResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryPageResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryStatusResponse;
import com.connect11.server.domain.inquiry.dto.response.InquirySummaryResponse;
import com.connect11.server.domain.inquiry.dto.response.InquiryTimes;
import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryMessage;
import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import com.connect11.server.domain.inquiry.exception.InquiryErrorCode;
import com.connect11.server.domain.inquiry.repository.InquiryMessageRepository;
import com.connect11.server.domain.inquiry.repository.InquiryRepository;
import com.connect11.server.domain.inquiry.service.InquiryService;
import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;
import com.connect11.server.domain.item.exception.ItemErrorCode;
import com.connect11.server.domain.item.repository.ItemRepository;
import com.connect11.server.domain.item.service.CategoryService;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import com.connect11.server.global.exception.CustomException;
import com.connect11.server.global.exception.ErrorCode;
import com.connect11.server.global.security.AuthUser;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InquiryServiceImpl implements InquiryService {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 100;

    private final InquiryRepository inquiryRepository;
    private final InquiryMessageRepository messageRepository;
    private final ItemRepository itemRepository;
    private final CategoryService categoryService;
    private final UserRepository userRepository;
    private final Clock clock;

    @Override
    @Transactional
    public InquiryDetailResponse create(Long studentId, InquiryCreateRequest request) {
        if (request.rentalId() != null) {
            throw new CustomException(ErrorCode.VALIDATION_ERROR, "대여 연결 문의는 아직 지원하지 않습니다.");
        }
        Item item = itemRepository.findById(request.itemId())
                .filter(found -> found.getOperationStatus() == ItemOperationStatus.ACTIVE)
                .orElseThrow(() -> new CustomException(ItemErrorCode.ITEM_NOT_FOUND));
        User author = loadUser(studentId);
        LocalDateTime now = now();

        Inquiry inquiry = inquiryRepository.save(Inquiry.open(author, item, normalizeTitle(request.title()), now));
        InquiryMessage first = messageRepository.save(InquiryMessage.write(inquiry, author, request.content(), now));
        return InquiryDetailResponse.of(inquiry, List.of(first));
    }

    @Override
    public InquiryPageResponse<InquirySummaryResponse> findMine(Long studentId, String status, Integer page,
                                                                Integer size) {
        return InquiryPageResponse.of(
                inquiryRepository.findMine(studentId, parseStatus(status), pageable(page, size)),
                InquirySummaryResponse::from);
    }

    @Override
    public InquiryDetailResponse findDetail(AuthUser user, UUID inquiryId) {
        Inquiry inquiry = loadAccessible(user, inquiryId, InquiryErrorCode.INQUIRY_ACCESS_DENIED.getMessage());
        return InquiryDetailResponse.of(inquiry, messageRepository.findByInquiryIdOrderByIdAsc(inquiryId));
    }

    @Override
    public InquiryPageResponse<AdminInquirySummaryResponse> search(String status, String itemCategory,
                                                                   LocalDate from, LocalDate to,
                                                                   Integer page, Integer size) {
        InquiryStatus parsedStatus = parseStatus(status);
        String category = normalizeCategory(itemCategory);
        if (from != null && to != null && from.isAfter(to)) {
            throw new CustomException(InquiryErrorCode.DATE_RANGE_INVALID);
        }
        Pageable pageable = pageable(page, size);
        return InquiryPageResponse.of(
                inquiryRepository.search(parsedStatus, category,
                        from == null ? null : from.atStartOfDay(),
                        to == null ? null : to.plusDays(1).atStartOfDay(),
                        pageable),
                AdminInquirySummaryResponse::from);
    }

    @Override
    @Transactional
    public InquiryMessageCreatedResponse addMessage(AuthUser user, UUID inquiryId,
                                                    InquiryMessageCreateRequest request) {
        String content = validateContent(request == null ? null : request.content());
        Inquiry inquiry = inquiryRepository.findByIdForUpdate(inquiryId)
                .orElseThrow(() -> new CustomException(InquiryErrorCode.INQUIRY_NOT_FOUND));
        if (!canAccess(user, inquiry)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        if (inquiry.isClosed()) {
            throw new CustomException(InquiryErrorCode.INQUIRY_CLOSED);
        }
        LocalDateTime now = now();
        InquiryMessage message = messageRepository.save(
                InquiryMessage.write(inquiry, loadUser(user.userId()), content, now));
        inquiry.touch(now);
        return InquiryMessageCreatedResponse.from(message);
    }

    @Override
    @Transactional
    public InquiryStatusResponse changeStatus(AuthUser user, UUID inquiryId, InquiryStatusUpdateRequest request) {
        Inquiry inquiry = inquiryRepository.findByIdForUpdate(inquiryId)
                .orElseThrow(() -> new CustomException(InquiryErrorCode.INQUIRY_NOT_FOUND));
        if (!canAccess(user, inquiry)) {
            throw new CustomException(InquiryErrorCode.INQUIRY_ACCESS_DENIED, "문의 접근 권한이 없습니다.");
        }
        if (inquiry.getStatus() == request.status()) {
            throw new CustomException(InquiryErrorCode.INQUIRY_STATUS_CONFLICT);
        }
        inquiry.changeStatus(request.status(), now());
        return InquiryStatusResponse.from(inquiry);
    }

    private Inquiry loadAccessible(AuthUser user, UUID inquiryId, String deniedMessage) {
        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new CustomException(InquiryErrorCode.INQUIRY_NOT_FOUND));
        if (!canAccess(user, inquiry)) {
            throw new CustomException(InquiryErrorCode.INQUIRY_ACCESS_DENIED, deniedMessage);
        }
        return inquiry;
    }

    private static boolean canAccess(AuthUser user, Inquiry inquiry) {
        if (user.role() == Role.ADMIN) {
            return true;
        }
        return user.role() == Role.STUDENT && inquiry.isAuthoredBy(user.userId());
    }

    private User loadUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHENTICATED));
    }

    private static InquiryStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return InquiryStatus.valueOf(status.trim());
        } catch (IllegalArgumentException e) {
            throw new CustomException(InquiryErrorCode.INQUIRY_STATUS_INVALID);
        }
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        String trimmed = category.trim();
        if (!categoryService.isRegistered(trimmed)) {
            throw new CustomException(InquiryErrorCode.INQUIRY_CATEGORY_INVALID);
        }
        return trimmed;
    }

    private static String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        return title.trim();
    }

    private static String validateContent(String content) {
        if (content == null) {
            throw new CustomException(ErrorCode.VALIDATION_ERROR);
        }
        if (content.isBlank() || content.length() > InquiryMessage.CONTENT_MAX_LENGTH) {
            throw new CustomException(InquiryErrorCode.INQUIRY_CONTENT_INVALID);
        }
        return content;
    }

    private static Pageable pageable(Integer page, Integer size) {
        int p = page == null ? 0 : page;
        int s = size == null ? DEFAULT_PAGE_SIZE : size;
        if (p < 0 || s < 1 || s > MAX_PAGE_SIZE) {
            throw new CustomException(ErrorCode.VALIDATION_ERROR);
        }
        return PageRequest.of(p, s);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock.withZone(InquiryTimes.ZONE));
    }
}

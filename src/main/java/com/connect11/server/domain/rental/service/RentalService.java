package com.connect11.server.domain.rental.service;

import com.connect11.server.domain.document.dto.RentalApplicationForm;
import com.connect11.server.domain.document.service.RentalApplicationPdf;
import com.connect11.server.domain.file.service.FileService;
import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.entity.ItemOperationStatus;
import com.connect11.server.domain.item.exception.ItemErrorCode;
import com.connect11.server.domain.item.repository.ItemRepository;
import com.connect11.server.domain.rental.dto.RentalCreateRequest;
import com.connect11.server.domain.rental.dto.RentalPageResponse;
import com.connect11.server.domain.rental.dto.RentalResponse;
import com.connect11.server.domain.rental.entity.Rental;
import com.connect11.server.domain.rental.entity.RentalStatus;
import com.connect11.server.domain.rental.exception.RentalErrorCode;
import com.connect11.server.domain.rental.repository.RentalRepository;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import com.connect11.server.global.exception.BusinessException;
import com.connect11.server.global.exception.ErrorCode;
import com.connect11.server.global.security.AuthUser;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RentalService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final RentalRepository rentalRepository;
    private final FileService fileService;
    private final RentalApplicationPdf applicationPdf;
    private final SignatureValidator signatureValidator;
    private final ItemRepository itemRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Transactional
    public RentalResponse apply(long userId, RentalCreateRequest request) {
        byte[] signature = signatureValidator.readPng(request.signature());
        User student = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        if (!student.isActive() || student.getRole() != Role.STUDENT) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        // 첫 신청에는 잠글 대여 행이 없으므로 물품을 먼저 잠그고 기간을 확인한다.
        Item item = lockActiveItem(request.itemId());
        Rental rental = Rental.apply(student, item, request.purpose(), request.desiredPickupDate(),
                request.expectedReturnDate(), now());
        requireAvailability(rental);
        // 검증 후 다시 인코딩한 PNG를 그대로 사용해 보관된 서명과 신청서의 서명을 일치시킨다.
        long signatureId = fileService.storeRentalSignature(signature);
        long applicationId = fileService.storeRentalApplication(signatureId, generateApplication(rental, signature));
        rental.attachSignedApplication(signatureId, applicationId);
        rentalRepository.save(rental);
        return RentalResponse.from(rental);
    }

    public RentalPageResponse mine(long userId, RentalStatus status, int page, int size) {
        return RentalPageResponse.from(rentalRepository.findMine(userId, status, pageable(page, size)));
    }

    public RentalResponse myDetail(long userId, long id) {
        requireId(id);
        return RentalResponse.from(rentalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(RentalService::notFound));
    }

    public byte[] signature(AuthUser user, long id) {
        return fileService.readRentalSignature(readableApplication(user, id).getSignatureFileId());
    }

    public byte[] application(AuthUser user, long id) {
        Rental rental = readableApplication(user, id);
        if (rental.getApplicationFileId() != null) {
            return fileService.readRentalApplication(rental.getApplicationFileId(), rental.getSignatureFileId());
        }
        // V10 이전 신청은 당시 정보와 서명으로만 생성한다. 조회로 새 파일을 저장하지 않는다.
        return generateApplication(rental, fileService.readRentalSignature(rental.getSignatureFileId()));
    }

    private byte[] generateApplication(Rental rental, byte[] signature) {
        var form = new RentalApplicationForm(rental.getStudentNumber(), rental.getApplicantName(),
                rental.getItemName(), rental.getAssetCode(), rental.getPurpose(), rental.getDesiredPickupDate(),
                rental.getExpectedReturnDate(), rental.getCreatedAt().toLocalDate());
        return applicationPdf.generate(form, signature);
    }

    private Rental readableApplication(AuthUser user, long id) {
        requireId(id);
        var rental = user.role() == Role.ADMIN
                ? rentalRepository.findByIdAndUserIsNotNull(id)
                : rentalRepository.findByIdAndUserId(id, user.userId());
        return rental.filter(application -> application.getSignatureFileId() != null)
                .orElseThrow(RentalService::notFound);
    }

    @Transactional
    public RentalResponse cancel(long userId, long id) {
        requireId(id);
        Rental rental = rentalRepository.lockMine(id, userId).orElseThrow(RentalService::notFound);
        rental.cancel();
        return RentalResponse.from(rental);
    }

    public RentalPageResponse applications(RentalStatus status, int page, int size) {
        return RentalPageResponse.from(rentalRepository.findApplications(status, pageable(page, size)));
    }

    public RentalResponse detail(long id) {
        requireId(id);
        return RentalResponse.from(rentalRepository.findByIdAndUserIsNotNull(id)
                .orElseThrow(RentalService::notFound));
    }

    @Transactional
    public RentalResponse approve(long id) {
        Rental rental = lockApplication(id);
        lockActiveItem(rental.getItem().getId());
        rental.approve(now().toLocalDate());
        requireAvailability(rental);
        return RentalResponse.from(rental);
    }

    @Transactional
    public RentalResponse reject(long id, String reason) {
        Rental rental = lockApplication(id);
        rental.reject(reason);
        return RentalResponse.from(rental);
    }

    @Transactional
    public RentalResponse checkout(long id) {
        Rental rental = lockApplication(id);
        lockActiveItem(rental.getItem().getId());
        // 승인 후 이전 대여가 연체된 경우 실제 지급을 막는다.
        rental.checkout(now());
        requireAvailability(rental);
        return RentalResponse.from(rental);
    }

    @Transactional
    public RentalResponse confirmReturn(long id) {
        Rental rental = lockApplication(id);
        rental.confirmReturn(now());
        return RentalResponse.from(rental);
    }

    private Rental lockApplication(long id) {
        requireId(id);
        return rentalRepository.lockApplication(id).orElseThrow(RentalService::notFound);
    }

    private Item lockActiveItem(long itemId) {
        Item item = itemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new BusinessException(ItemErrorCode.ITEM_NOT_FOUND));
        if (item.getOperationStatus() != ItemOperationStatus.ACTIVE) {
            throw new BusinessException(RentalErrorCode.ITEM_NOT_RENTABLE);
        }
        return item;
    }

    private void requireAvailability(Rental rental) {
        if (rentalRepository.existsBlockingRental(rental.getItem().getId(), rental.getDesiredPickupDate(),
                rental.getExpectedReturnDate(), rental.getId(),
                Set.of(RentalStatus.PENDING, RentalStatus.APPROVED), RentalStatus.RENTED)) {
            throw new BusinessException(RentalErrorCode.RENTAL_PERIOD_CONFLICT);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock.withZone(SEOUL));
    }

    private static PageRequest pageable(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    }

    private static void requireId(long id) {
        if (id < 1) throw new BusinessException(ErrorCode.VALIDATION_ERROR);
    }

    private static BusinessException notFound() {
        return new BusinessException(RentalErrorCode.RENTAL_NOT_FOUND);
    }
}

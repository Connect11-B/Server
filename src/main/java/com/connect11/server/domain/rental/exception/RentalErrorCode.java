package com.connect11.server.domain.rental.exception;

import com.connect11.server.global.common.CustomErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum RentalErrorCode implements CustomErrorCode {
    INVALID_RENTAL_PERIOD(HttpStatus.BAD_REQUEST, "수령일은 오늘부터, 반납일은 수령일 다음 날부터 선택해 주세요."),
    INVALID_SIGNATURE(HttpStatus.BAD_REQUEST, "빈 서명은 제출할 수 없습니다. PNG 형식의 서명을 확인해 주세요."),
    RENTAL_NOT_FOUND(HttpStatus.NOT_FOUND, "대여 신청을 찾을 수 없습니다."),
    ITEM_NOT_RENTABLE(HttpStatus.CONFLICT, "현재 대여할 수 없는 물품입니다."),
    RENTAL_PERIOD_CONFLICT(HttpStatus.CONFLICT, "이미 대여 중이거나 신청 기간이 겹칩니다."),
    RENTAL_STATUS_CONFLICT(HttpStatus.CONFLICT, "현재 신청 상태에서는 처리할 수 없습니다."),
    RENTAL_DATE_CONFLICT(HttpStatus.CONFLICT, "신청 기간을 확인해 주세요.");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getErrorCode() {
        return name();
    }
}

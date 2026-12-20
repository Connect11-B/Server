package com.connect11.server.domain.inquiry.exception;

import com.connect11.server.global.common.CustomErrorCode;
import org.springframework.http.HttpStatus;

public enum InquiryErrorCode implements CustomErrorCode {
    INQUIRY_STATUS_INVALID(HttpStatus.BAD_REQUEST, "문의 상태가 올바르지 않습니다."),
    INQUIRY_CATEGORY_INVALID(HttpStatus.BAD_REQUEST, "문의 분류가 올바르지 않습니다."),
    INQUIRY_CONTENT_INVALID(HttpStatus.BAD_REQUEST, "메시지 내용을 확인해 주세요."),
    DATE_RANGE_INVALID(HttpStatus.BAD_REQUEST, "날짜 범위를 확인해 주세요."),
    INQUIRY_ACCESS_DENIED(HttpStatus.FORBIDDEN, "본인의 문의만 조회할 수 있습니다."),
    INQUIRY_NOT_FOUND(HttpStatus.NOT_FOUND, "문의를 찾을 수 없습니다."),
    INQUIRY_CLOSED(HttpStatus.CONFLICT, "종료된 문의에는 메시지를 등록할 수 없습니다."),
    INQUIRY_STATUS_CONFLICT(HttpStatus.CONFLICT, "요청한 상태로 변경할 수 없습니다.");

    private final HttpStatus status;
    private final String message;

    InquiryErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return status;
    }

    @Override
    public String getErrorCode() {
        return name();
    }

    @Override
    public String getMessage() {
        return message;
    }
}

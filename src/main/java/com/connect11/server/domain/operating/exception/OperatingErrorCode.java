package com.connect11.server.domain.operating.exception;

import com.connect11.server.global.common.CustomErrorCode;
import org.springframework.http.HttpStatus;

public enum OperatingErrorCode implements CustomErrorCode {
    OPERATING_EXCEPTION_DUPLICATE(HttpStatus.CONFLICT, "해당 날짜와 작업 유형의 예외 일정이 이미 등록되어 있습니다.");

    private final HttpStatus status;
    private final String message;

    OperatingErrorCode(HttpStatus status, String message) {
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

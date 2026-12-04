package com.connect11.server.domain.item.exception;

import com.connect11.server.global.common.CustomErrorCode;
import org.springframework.http.HttpStatus;

public enum ItemErrorCode implements CustomErrorCode {
    INVALID_FILTER(HttpStatus.BAD_REQUEST, "지원하지 않는 필터입니다."),
    INVALID_CURSOR(HttpStatus.BAD_REQUEST, "페이지 커서가 유효하지 않습니다.");

    private final HttpStatus status;
    private final String message;

    ItemErrorCode(HttpStatus status, String message) {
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

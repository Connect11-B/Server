package com.connect11.server.domain.document.exception;

import com.connect11.server.global.common.CustomErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum DocumentErrorCode implements CustomErrorCode {
    DOCUMENT_UNSUPPORTED_CHARACTER(HttpStatus.BAD_REQUEST, "신청서에 표시할 수 없는 문자가 포함되어 있습니다."),
    DOCUMENT_GENERATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "대여 신청서를 생성하지 못했습니다."),
    DOCUMENT_ENCRYPTION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "대여 문서를 암호화하지 못했습니다."),
    DOCUMENT_DECRYPTION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "보관된 대여 문서를 열 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getErrorCode() {
        return name();
    }
}

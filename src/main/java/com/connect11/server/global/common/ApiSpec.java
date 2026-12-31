package com.connect11.server.global.common;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ApiSpec implements CustomResponseKind {

    EMAIL_SEND("POST", "/api/v1/auth/email/send", "이메일 인증 코드 발송", HttpStatus.OK),
    EMAIL_VERIFY("POST", "/api/v1/auth/email/verify", "이메일 인증 코드 검증", HttpStatus.OK),
    SIGNUP("POST", "/api/v1/auth/signup", "회원가입", HttpStatus.CREATED),
    AUTH_LOGIN("POST", "/api/v1/auth/login", "로그인", HttpStatus.OK),
    AUTH_REFRESH("POST", "/api/v1/auth/refresh", "토큰 재발급", HttpStatus.OK),
    LOGOUT("POST", "/api/v1/auth/logout", "로그아웃", HttpStatus.NO_CONTENT),
    PASSWORD_RESET("POST", "/api/v1/password/reset", "비밀번호 재설정", HttpStatus.OK),
    ITEM_CATEGORIES("GET", "/api/v1/categories", "공개 물품 카테고리 조회", HttpStatus.OK),
    ITEM_LIST("GET", "/api/v1/items", "공개 물품 목록 조회", HttpStatus.OK),
    ITEM_DETAIL("GET", "/api/v1/items/{itemId}", "물품 상세 조회", HttpStatus.OK),
    ITEM_CREATE("POST", "/api/v1/admin/items", "물품 등록", HttpStatus.CREATED),
    ITEM_UPDATE("PATCH", "/api/v1/admin/items/{itemId}", "물품 정보 수정", HttpStatus.OK),
    ITEM_STATUS_UPDATE("PATCH", "/api/v1/admin/items/{itemId}/status", "물품 운영 상태 변경", HttpStatus.OK),
    ADMIN_ITEM_LIST("GET", "/api/v1/admin/items", "관리자 물품 목록 조회", HttpStatus.OK),
    ITEM_IMAGE_UPLOAD("POST", "/api/v1/admin/files/images", "물품 이미지 업로드", HttpStatus.CREATED),
    ITEM_IMAGE_READ("GET", "/api/v1/files/images/{fileId}", "물품 이미지 조회", HttpStatus.OK),
    INQUIRY_CREATE("POST", "/api/v1/inquiries", "문의 대화방 생성", HttpStatus.CREATED),
    MY_INQUIRY_LIST("GET", "/api/v1/inquiries/me", "내 문의 목록 조회", HttpStatus.OK),
    INQUIRY_DETAIL("GET", "/api/v1/inquiries/{inquiryId}", "문의 대화방 상세 조회", HttpStatus.OK),
    ADMIN_INQUIRY_LIST("GET", "/api/v1/admin/inquiries", "관리자 문의 대화방 목록 조회", HttpStatus.OK),
    INQUIRY_MESSAGE_CREATE("POST", "/api/v1/inquiries/{inquiryId}/messages", "문의 메시지 등록", HttpStatus.CREATED),
    INQUIRY_STATUS_UPDATE("PATCH", "/api/v1/inquiries/{inquiryId}/status", "문의 대화방 상태 변경", HttpStatus.OK),
    RENTAL_CREATE("POST", "/api/v1/rentals", "대여 신청", HttpStatus.CREATED),
    RENTAL_LIST("GET", "/api/v1/rentals/me", "내 대여 목록 조회", HttpStatus.OK),
    RENTAL_DETAIL("GET", "/api/v1/rentals/me/{rentalId}", "내 대여 상세 조회", HttpStatus.OK),
    RENTAL_CANCEL("POST", "/api/v1/rentals/{rentalId}/cancel", "대여 신청 취소", HttpStatus.OK),
    RENTAL_SIGNATURE("GET", "/api/v1/rentals/{rentalId}/signature", "대여 신청 서명 조회", HttpStatus.OK),
    RENTAL_APPLICATION("GET", "/api/v1/rentals/{rentalId}/application.pdf", "대여 신청서 다운로드", HttpStatus.OK),
    ADMIN_RENTAL_LIST("GET", "/api/v1/admin/rentals", "관리자 대여 목록 조회", HttpStatus.OK),
    ADMIN_RENTAL_DETAIL("GET", "/api/v1/admin/rentals/{rentalId}", "관리자 대여 상세 조회", HttpStatus.OK),
    RENTAL_APPROVE("POST", "/api/v1/admin/rentals/{rentalId}/approve", "대여 승인", HttpStatus.OK),
    RENTAL_REJECT("POST", "/api/v1/admin/rentals/{rentalId}/reject", "대여 반려", HttpStatus.OK),
    RENTAL_CHECKOUT("POST", "/api/v1/admin/rentals/{rentalId}/checkout", "물품 지급", HttpStatus.OK),
    RENTAL_RETURN("POST", "/api/v1/admin/rentals/{rentalId}/return", "물품 반납", HttpStatus.OK),
    UNKNOWN(null, null, "알 수 없는 API", HttpStatus.OK);

    private final String method;
    private final String path;
    private final String name;
    private final HttpStatus httpStatus;

    @Override
    public String getFeatureCode() {
        return name();
    }

    public static CustomResponseKind find(String method, String uri) {
        for (ApiSpec spec : values()) {
            if (spec != UNKNOWN && spec.method.equalsIgnoreCase(method) && spec.path.equals(uri)) {
                return spec;
            }
            if (spec != UNKNOWN && spec.method.equalsIgnoreCase(method) && spec.path.contains("{rentalId}")
                    && uri.matches(spec.path.replace(".", "\\.").replace("{rentalId}", "[^/]+"))) {
                return spec;
            }
        }
        if ("GET".equalsIgnoreCase(method) && uri.matches("/api/v1/items/[^/]+")) return ITEM_DETAIL;
        if ("PATCH".equalsIgnoreCase(method) && uri.matches("/api/v1/admin/items/[^/]+/status")) {
            return ITEM_STATUS_UPDATE;
        }
        if ("PATCH".equalsIgnoreCase(method) && uri.matches("/api/v1/admin/items/[^/]+")) return ITEM_UPDATE;
        if ("GET".equalsIgnoreCase(method) && uri.matches("/api/v1/files/images/[^/]+")) return ITEM_IMAGE_READ;
        if ("GET".equalsIgnoreCase(method) && uri.matches("/api/v1/inquiries/[^/]+")) return INQUIRY_DETAIL;
        if ("POST".equalsIgnoreCase(method) && uri.matches("/api/v1/inquiries/[^/]+/messages")) {
            return INQUIRY_MESSAGE_CREATE;
        }
        if ("PATCH".equalsIgnoreCase(method) && uri.matches("/api/v1/inquiries/[^/]+/status")) {
            return INQUIRY_STATUS_UPDATE;
        }
        return UNKNOWN;
    }
}

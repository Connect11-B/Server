package com.connect11.server.domain.inquiry.dto.response;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public final class InquiryTimes {

    public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private InquiryTimes() {
    }

    public static OffsetDateTime toOffset(LocalDateTime time) {
        return time == null ? null : time.atZone(ZONE).toOffsetDateTime();
    }
}

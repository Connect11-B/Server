package com.connect11.server.domain.document.dto;

import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record RentalApplicationForm(
        String studentNumber, String applicantName, String itemName, String assetCode, String purpose,
        LocalDate pickupDate, LocalDate returnDate, LocalDate applicationDate
) {
    private static final Pattern PREFIXED_NAME = Pattern.compile("^([0-9]{4})\\s*(\\p{L}.*)$");

    public RentalApplicationForm {
        // 학번을 따로 저장하지 않던 계정은 '1208홍길동' 형식의 신청 당시 이름만 보완에 사용한다.
        applicantName = applicantName.strip();
        Matcher prefixed = PREFIXED_NAME.matcher(applicantName);
        if (prefixed.matches() && (studentNumber == null || studentNumber.isBlank()
                || prefixed.group(1).equals(studentNumber))) {
            studentNumber = prefixed.group(1);
            applicantName = prefixed.group(2);
        }
    }
}

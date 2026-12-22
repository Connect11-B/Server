package com.connect11.server.domain.user.dto.response;

import com.connect11.server.domain.user.entity.User;

public record MyInfoResponse(String studentNumber) {

    public static MyInfoResponse from(User user) {
        return new MyInfoResponse(user.getStudentNumber());
    }
}

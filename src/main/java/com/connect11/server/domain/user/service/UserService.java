package com.connect11.server.domain.user.service;

import com.connect11.server.domain.user.dto.response.MyInfoResponse;

public interface UserService {

    MyInfoResponse getMyInfo(Long userId);
}

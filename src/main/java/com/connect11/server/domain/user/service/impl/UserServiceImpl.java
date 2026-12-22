package com.connect11.server.domain.user.service.impl;

import com.connect11.server.domain.user.dto.response.MyInfoResponse;
import com.connect11.server.domain.user.repository.UserRepository;
import com.connect11.server.domain.user.service.UserService;
import com.connect11.server.global.exception.CustomException;
import com.connect11.server.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    @Override
    public MyInfoResponse getMyInfo(Long userId) {
        return userRepository.findById(userId)
                .map(MyInfoResponse::from)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHENTICATED));
    }
}

package com.ecom.platform.user.service;

import com.ecom.platform.user.dto.UserRegisterRequest;
import com.ecom.platform.user.dto.UserResponse;

public interface UserService {

    UserResponse register(UserRegisterRequest request);

    UserResponse getUserById(Long id);

    UserResponse getUserByEmail(String email);
}
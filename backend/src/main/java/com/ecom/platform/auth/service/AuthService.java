package com.ecom.platform.auth.service;

import com.ecom.platform.auth.dto.AuthResponse;
import com.ecom.platform.auth.dto.LoginRequest;

public interface AuthService {

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(String refreshToken);

    void logout(String refreshToken);
}
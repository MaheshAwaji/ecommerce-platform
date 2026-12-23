package com.ecom.platform.auth.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType, // always "Bearer"
        long expiresIn    // seconds, for frontend to schedule silent refresh
) {
}
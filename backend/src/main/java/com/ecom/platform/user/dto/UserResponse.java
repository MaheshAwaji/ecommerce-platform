package com.ecom.platform.user.dto;

import java.time.LocalDateTime;
import java.util.Set;

// NOTE: password is deliberately never included here
public record UserResponse(
        Long id,
        String email,
        String name,
        boolean enabled,
        Set<String> roles,
        LocalDateTime createdAt
) {
}
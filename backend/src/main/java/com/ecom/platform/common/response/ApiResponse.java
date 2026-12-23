package com.ecom.platform.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * WHY a standard envelope for every response:
 * Frontend code can write ONE Axios interceptor that always looks at
 * `success` / `data` / `errors` instead of guessing each endpoint's shape.
 * This is the same pattern used by Stripe, GitHub, and most enterprise APIs.
 *
 * Using a Java record (not a class) - immutable, concise, no Lombok needed here.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        T data,
        String message,
        Instant timestamp,
        List<ApiError> errors
) {
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, data, null, Instant.now(), null);
    }

    public static <T> ApiResponse<T> success(T data, String message) {
        return new ApiResponse<>(true, data, message, Instant.now(), null);
    }

    public static <T> ApiResponse<T> error(String message, List<ApiError> errors) {
        return new ApiResponse<>(false, null, message, Instant.now(), errors);
    }
}

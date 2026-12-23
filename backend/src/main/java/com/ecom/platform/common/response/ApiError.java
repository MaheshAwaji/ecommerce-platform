package com.ecom.platform.common.response;

/**
 * Structured error detail - lets the frontend map a specific field
 * (e.g. "email") to a specific validation message without string parsing.
 */
public record ApiError(
        String field,   // null for non-field-specific errors (e.g. business rule violations)
        String code,    // machine-readable, e.g. "INSUFFICIENT_STOCK", "INVALID_EMAIL_FORMAT"
        String message  // human-readable
) {
}

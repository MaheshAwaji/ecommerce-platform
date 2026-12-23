package com.ecom.platform.common.exception;

/**
 * WHY a dedicated exception per failure category (this one, plus
 * BusinessRuleException, DuplicateResourceException below) instead of
 * throwing generic RuntimeException everywhere:
 * The GlobalExceptionHandler maps each exception TYPE to a specific HTTP
 * status + error code. Generic exceptions force fragile string-matching
 * ("if message.contains(...)") to decide the response - a real anti-pattern.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Object identifier) {
        super("%s not found with identifier: %s".formatted(resource, identifier));
    }
}

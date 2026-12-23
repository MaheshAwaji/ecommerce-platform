package com.ecom.platform.common.exception;

import lombok.Getter;

/**
 * For domain rule violations, e.g. "cannot cancel a SHIPPED order",
 * "insufficient stock". Carries a machine-readable errorCode so the
 * frontend can branch on it (i18n, specific UI treatment) without
 * parsing the human-readable message.
 */
@Getter
public class BusinessRuleException extends RuntimeException {

    private final String errorCode;

    public BusinessRuleException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}

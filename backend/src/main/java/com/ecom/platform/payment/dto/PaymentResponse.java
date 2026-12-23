package com.ecom.platform.payment.dto;

import com.ecom.platform.payment.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long orderId,
        PaymentStatus status,
        String txnRef,
        BigDecimal amount,
        LocalDateTime createdAt
) {
}
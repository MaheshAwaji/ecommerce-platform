package com.ecom.platform.payment.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * WHY paymentMethod exists even though this is a mock gateway: keeps the
 * API contract stable for when a real gateway (Stripe/Razorpay) is
 * integrated later - the frontend form doesn't need to change, only the
 * service implementation does.
 */
public record PaymentRequest(
        @NotBlank(message = "Payment method is required")
        String paymentMethod // e.g. "CARD", "UPI", "NET_BANKING" - mock accepts any non-blank value
) {
}
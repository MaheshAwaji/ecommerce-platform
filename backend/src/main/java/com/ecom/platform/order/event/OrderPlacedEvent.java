package com.ecom.platform.order.event;

import java.math.BigDecimal;

/**
 * WHY a dedicated event record, separate from OrderResponse (the API
 * DTO): these serve DIFFERENT consumers with different needs. OrderResponse
 * is shaped for the FRONTEND (full item list, formatted for display).
 * This event is shaped for OTHER BACKEND SERVICES/listeners (just enough
 * data to send a confirmation email) - keeping them separate means the
 * Kafka message contract doesn't have to change every time the frontend's
 * display needs change, and vice versa.
 */
public record OrderPlacedEvent(
        Long orderId,
        Long userId,
        String userEmail,
        BigDecimal totalAmount
) {
}
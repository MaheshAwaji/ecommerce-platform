package com.ecom.platform.order.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long productId,
        String productName,
        Integer quantity,
        BigDecimal priceAtOrder,
        BigDecimal lineTotal
) {
}
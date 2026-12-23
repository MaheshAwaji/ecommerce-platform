package com.ecom.platform.recommendation.dto;

import java.math.BigDecimal;

public record ProductRecommendation(
        Long productId,
        String name,
        BigDecimal price,
        String reason // AI-generated ("You bought running shoes - these socks pair well") or rule-based fallback
) {
}
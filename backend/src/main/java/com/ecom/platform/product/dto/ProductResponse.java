package com.ecom.platform.product.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer stockQty,
        String categoryName,
        Long categoryId,
        List<String> imageUrls,
        LocalDateTime createdAt
) {
}

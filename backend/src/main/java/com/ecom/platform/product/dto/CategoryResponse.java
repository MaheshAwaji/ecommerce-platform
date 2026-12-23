package com.ecom.platform.product.dto;

import java.util.List;

public record CategoryResponse(
        Long id,
        String name,
        Long parentId,
        List<CategoryResponse> children // populated only by getCategoryTree(), null otherwise
) {
}
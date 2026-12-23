package com.ecom.platform.common.response;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * WHY wrap Spring's Page<T> instead of returning it directly:
 * Page<T> serializes ~15 internal Spring fields (pageable, sort details, etc.)
 * that leak implementation details and bloat the payload. We extract only
 * what the frontend actually needs to render pagination controls.
 */
public record PageResponse<T>(
        List<T> content,
        int pageNumber,
        int pageSize,
        long totalElements,
        int totalPages,
        boolean last
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}

package com.ecom.platform.review.dto;

public record ProductRatingSummary(
        Long productId,
        Double averageRating,
        Long totalReviews
) {
}
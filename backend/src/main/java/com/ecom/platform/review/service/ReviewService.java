package com.ecom.platform.review.service;

import com.ecom.platform.review.dto.ProductRatingSummary;
import com.ecom.platform.review.dto.ReviewRequest;
import com.ecom.platform.review.dto.ReviewResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ReviewService {

    ReviewResponse createReview(Long userId, ReviewRequest request);

    Page<ReviewResponse> getReviewsForProduct(Long productId, Pageable pageable);

    ProductRatingSummary getRatingSummary(Long productId);

    void deleteReview(Long reviewId, Long userId);
}
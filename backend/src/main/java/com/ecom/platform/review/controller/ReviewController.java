package com.ecom.platform.review.controller;

import com.ecom.platform.auth.security.UserPrincipal;
import com.ecom.platform.common.response.ApiResponse;
import com.ecom.platform.common.response.PageResponse;
import com.ecom.platform.review.dto.ProductRatingSummary;
import com.ecom.platform.review.dto.ReviewRequest;
import com.ecom.platform.review.dto.ReviewResponse;
import com.ecom.platform.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reviews")
@RequiredArgsConstructor
@Tag(name = "Reviews", description = "Product ratings and reviews")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    public ResponseEntity<ApiResponse<ReviewResponse>> createReview(
            @AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(reviewService.createReview(principal.getId(), request), "Review submitted"));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<ApiResponse<PageResponse<ReviewResponse>>> getReviews(
            @PathVariable Long productId,
            @PageableDefault(size = 10, sort = "createdAt") Pageable pageable) {
        var page = reviewService.getReviewsForProduct(productId, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(page)));
    }

    @GetMapping("/product/{productId}/summary")
    @Operation(summary = "Get average rating and total review count for a product")
    public ResponseEntity<ApiResponse<ProductRatingSummary>> getRatingSummary(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.success(reviewService.getRatingSummary(productId)));
    }

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<ApiResponse<Void>> deleteReview(
            @PathVariable Long reviewId, @AuthenticationPrincipal UserPrincipal principal) {
        reviewService.deleteReview(reviewId, principal.getId());
        return ResponseEntity.ok(ApiResponse.success(null, "Review deleted"));
    }
}
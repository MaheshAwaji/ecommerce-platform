package com.ecom.platform.review.service.impl;

import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.common.exception.DuplicateResourceException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.repository.ProductRepository;
import com.ecom.platform.review.dto.ProductRatingSummary;
import com.ecom.platform.review.dto.ReviewRequest;
import com.ecom.platform.review.dto.ReviewResponse;
import com.ecom.platform.review.entity.Review;
import com.ecom.platform.review.repository.ReviewRepository;
import com.ecom.platform.review.service.ReviewService;
import com.ecom.platform.user.entity.User;
import com.ecom.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public ReviewResponse createReview(Long userId, ReviewRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.productId()));

        if (reviewRepository.existsByProductIdAndUserId(request.productId(), userId)) {
            throw new DuplicateResourceException("You have already reviewed this product");
        }

        Review review = Review.builder()
                .product(product)
                .user(user)
                .rating(request.rating())
                .comment(request.comment())
                .build();

        return toResponse(reviewRepository.save(review));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReviewResponse> getReviewsForProduct(Long productId, Pageable pageable) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product", productId);
        }
        return reviewRepository.findByProductId(productId, pageable).map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductRatingSummary getRatingSummary(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product", productId);
        }
        Double avg = reviewRepository.findAverageRatingByProductId(productId);
        long count = reviewRepository.countByProductId(productId);
        double rounded = avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0;
        return new ProductRatingSummary(productId, rounded, count);
    }

    @Override
    @Transactional
    public void deleteReview(Long reviewId, Long userId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));

        if (!review.getUser().getId().equals(userId)) {
            throw new BusinessRuleException("NOT_REVIEW_OWNER", "You can only delete your own reviews");
        }

        reviewRepository.delete(review);
    }

    private ReviewResponse toResponse(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getProduct().getId(),
                review.getUser().getId(),
                review.getUser().getName(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt()
        );
    }
}
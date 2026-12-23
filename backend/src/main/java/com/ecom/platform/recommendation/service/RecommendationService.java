package com.ecom.platform.recommendation.service;

import com.ecom.platform.recommendation.dto.ProductRecommendation;

import java.util.List;

public interface RecommendationService {
    List<ProductRecommendation> getRecommendations(Long userId, int limit);
}
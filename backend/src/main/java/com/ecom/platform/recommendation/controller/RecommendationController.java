package com.ecom.platform.recommendation.controller;

import com.ecom.platform.auth.security.UserPrincipal;
import com.ecom.platform.common.response.ApiResponse;
import com.ecom.platform.recommendation.dto.ProductRecommendation;
import com.ecom.platform.recommendation.service.RecommendationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
@Tag(name = "Recommendations", description = "AI-powered personalized product recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    @GetMapping
    @Operation(summary = "Get personalized product recommendations for the current user")
    public ResponseEntity<ApiResponse<List<ProductRecommendation>>> getRecommendations(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "5") int limit) {
        var recommendations = recommendationService.getRecommendations(principal.getId(), limit);
        return ResponseEntity.ok(ApiResponse.success(recommendations));
    }
}
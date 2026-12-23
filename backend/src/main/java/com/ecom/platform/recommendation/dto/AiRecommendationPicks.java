package com.ecom.platform.recommendation.dto;

import java.util.List;

/**
 * WHY the AI only returns productId + reason, NOT name/price: the LLM
 * should never be the SOURCE OF TRUTH for catalog data it could get wrong
 * (hallucinated price, wrong name) - we only ask it to CHOOSE from a list
 * of real candidate products we already fetched from the database, and
 * explain WHY. The actual name/price shown to the user always comes from
 * our own Product entity, merged back in by RecommendationServiceImpl.
 */
public record AiRecommendationPicks(List<Pick> picks) {
    public record Pick(Long productId, String reason) {}
}
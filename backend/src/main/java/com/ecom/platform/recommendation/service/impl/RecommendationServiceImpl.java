package com.ecom.platform.recommendation.service.impl;

import com.ecom.platform.order.entity.Order;
import com.ecom.platform.order.repository.OrderRepository;
import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.repository.ProductRepository;
import com.ecom.platform.recommendation.dto.AiRecommendationPicks;
import com.ecom.platform.recommendation.dto.ProductRecommendation;
import com.ecom.platform.recommendation.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * WHY this class NEVER lets an AI failure become a user-facing error:
 * a recommendation is a "nice to have" enhancement, not a core business
 * function - unlike, say, payment processing. If OpenAI is down, rate-
 * limited, misconfigured, or simply not configured at all (no API key),
 * the user should still see SOME reasonable recommendations, just with
 * simpler rule-based reasoning instead of AI-generated explanations.
 * This graceful-degradation pattern (try AI, catch broadly, fall back to
 * a deterministic rule) is a common real-world pattern for any
 * AI-enhanced (but non-critical) feature.
 */
@Service
@RequiredArgsConstructor
public class RecommendationServiceImpl implements RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationServiceImpl.class);

    private final ChatClient.Builder chatClientBuilder;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    @Value("${spring.ai.openai.api-key:}")
    private String openAiApiKey;

    @Override
    @Transactional(readOnly = true)
    public List<ProductRecommendation> getRecommendations(Long userId, int limit) {
        List<Product> candidates = fetchCandidates(userId, limit * 3); // over-fetch so the AI has real choices to pick from

        if (candidates.isEmpty()) {
            return List.of();
        }

        // WHY check for a blank API key BEFORE attempting any AI call:
        // avoids a guaranteed, slow, doomed-to-fail network call when we
        // already know it can't succeed - fail fast to the fallback path
        // instead of waiting for a timeout/auth error from OpenAI's API.
        if (!StringUtils.hasText(openAiApiKey) || "disabled".equals(openAiApiKey)) {
            log.info("No OpenAI API key configured - using rule-based recommendations");
            return ruleBasedFallback(candidates, limit);
        }

        try {
            return aiPoweredRecommendations(candidates, limit);
        } catch (Exception ex) {
            // WHY catch broadly (Exception, not a specific AI exception
            // type): OpenAI client failures can surface as network
            // timeouts, auth errors, rate-limit errors, or malformed
            // response parsing errors - ALL of them should result in the
            // same graceful fallback, not a 500 to the end user.
            log.warn("AI recommendation call failed, falling back to rule-based: {}", ex.getMessage());
            return ruleBasedFallback(candidates, limit);
        }
    }

    private List<Product> fetchCandidates(Long userId, int fetchSize) {
        List<Order> pastOrders = orderRepository.findByUserId(userId, PageRequest.of(0, 20)).getContent();

        List<Long> purchasedProductIds = pastOrders.stream()
                .flatMap(o -> o.getOrderItems().stream())
                .map(item -> item.getProduct().getId())
                .distinct()
                .collect(Collectors.toList());

        List<Long> purchasedCategoryIds = pastOrders.stream()
                .flatMap(o -> o.getOrderItems().stream())
                .map(item -> item.getProduct().getCategory().getId())
                .distinct()
                .collect(Collectors.toList());

        if (purchasedCategoryIds.isEmpty()) {
            // WHY fall back to "recent in-stock" for a user with no order
            // history: a brand-new customer has no purchase signal to
            // personalize from - showing them nothing would be worse than
            // showing generically popular/recent items.
            return productRepository.findRecentInStock(PageRequest.of(0, fetchSize));
        }

        // WHY pass an empty list placeholder if purchasedProductIds is
        // empty: the JPQL "NOT IN ()" with zero elements is invalid SQL -
        // guard with a dummy value that will never match a real ID.
        List<Long> excludeIds = purchasedProductIds.isEmpty() ? List.of(-1L) : purchasedProductIds;

        return productRepository.findCandidatesByCategoryIds(
                purchasedCategoryIds, excludeIds, PageRequest.of(0, fetchSize));
    }

    private List<ProductRecommendation> ruleBasedFallback(List<Product> candidates, int limit) {
        return candidates.stream()
                .limit(limit)
                .map(p -> new ProductRecommendation(
                        p.getId(), p.getName(), p.getPrice(),
                        "Popular in " + p.getCategory().getName()))
                .collect(Collectors.toList());
    }

    /**
     * WHY .entity(AiRecommendationPicks.class) instead of parsing raw
     * text: Spring AI's structured output converter automatically
     * generates a JSON-schema instruction appended to the prompt AND
     * parses the model's JSON response back into our Java record - no
     * manual JSON parsing, no fragile regex/string-splitting on the raw
     * model output.
     */
    private List<ProductRecommendation> aiPoweredRecommendations(List<Product> candidates, int limit) {
        Map<Long, Product> candidatesById = candidates.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        String candidateList = candidates.stream()
                .map(p -> "id=%d, name=%s, category=%s, price=$%s".formatted(
                        p.getId(), p.getName(), p.getCategory().getName(), p.getPrice()))
                .collect(Collectors.joining("\n"));

        String prompt = """
                You are a product recommendation assistant for an e-commerce store.
                Given this list of candidate products, pick the %d BEST ones to
                recommend and write a short, one-sentence, friendly reason for each
                (max 15 words per reason). Only pick from the candidates below -
                never invent a product or ID that isn't listed.

                Candidates:
                %s
                """.formatted(limit, candidateList);

        AiRecommendationPicks picks = chatClientBuilder.build()
                .prompt(prompt)
                .call()
                .entity(AiRecommendationPicks.class);

        return picks.picks().stream()
                // WHY filter out any picked ID not present in candidatesById:
                // a final defensive check - even with clear prompt
                // instructions, an LLM could still occasionally return an
                // ID that doesn't match a real candidate. Silently
                // dropping an invalid pick is safer than crashing or
                // showing a broken recommendation card.
                .filter(pick -> candidatesById.containsKey(pick.productId()))
                .limit(limit)
                .map(pick -> {
                    Product product = candidatesById.get(pick.productId());
                    return new ProductRecommendation(product.getId(), product.getName(), product.getPrice(), pick.reason());
                })
                .collect(Collectors.toList());
    }
}
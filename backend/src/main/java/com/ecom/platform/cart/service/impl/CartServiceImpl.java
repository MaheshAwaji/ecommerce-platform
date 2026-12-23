package com.ecom.platform.cart.service.impl;

import com.ecom.platform.cart.dto.CartItemRequest;
import com.ecom.platform.cart.dto.CartItemResponse;
import com.ecom.platform.cart.dto.CartResponse;
import com.ecom.platform.cart.service.CartService;
import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * WHY this class can COMPLETELY replace CartServiceImpl (the old MySQL/JPA one)
 * with ZERO changes needed in CartController: both implement the same
 * CartService interface (Phase 3 design decision, made specifically to enable
 * this swap). The controller, the frontend, the API contract - none of it
 * changes. Only the STORAGE MECHANISM does.
 *
 * WHY Redis is the right tool now that it's available: a cart is ephemeral
 * (most carts are abandoned, not converted), high-write relative to
 * reads-per-item, and doesn't need relational integrity (foreign keys,
 * transactions across rows) - all things MySQL is "wasting" effort guaranteeing
 * for data that doesn't need those guarantees. Redis gives us fast in-memory
 * reads/writes and, via TTL, AUTOMATIC cart expiry (abandoned carts just vanish
 * after 7 days - no cron job or manual cleanup needed, unlike the old
 * cart_items table which would accumulate forever without a separate cleanup
 * job).
 *
 * DATA MODEL: one Redis HASH per user, key = "cart:{userId}", field = productId
 * (as string), value = quantity (as string). We do NOT store product name/price
 * in Redis - those are looked up fresh from ProductRepository on every read.
 * WHY: Redis would otherwise hold a STALE COPY of the price - if the product
 * price changes, every existing cart's snapshot would silently show the old
 * price. Always reading live product data avoids that entirely, at the cost of
 * one extra DB call per cart view (an acceptable tradeoff for a cart, which is
 * viewed far less often than it's mutated).
 */
@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

	private final RedisTemplate<String, Object> redisTemplate;
	private final ProductRepository productRepository;

	// WHY a 7-day TTL on the cart key: abandoned carts (the vast majority
	// of carts, industry-wide) should not live forever. This single
	// expire() call gives us automatic cleanup with no scheduled job -
	// something the old MySQL cart_items table never had.
	private static final Duration CART_TTL = Duration.ofDays(7);

	private String cartKey(Long userId) {
		return "cart:" + userId;
	}

	private HashOperations<String, Object, Object> hashOps() {
		return redisTemplate.opsForHash();
	}

	@Override
	public CartResponse getCart(Long userId) {
		Map<Object, Object> rawItems = hashOps().entries(cartKey(userId));
		return buildResponse(rawItems);
	}

	@Override
	public CartResponse addItem(Long userId, CartItemRequest request) {
		Product product = productRepository.findById(request.productId())
				.orElseThrow(() -> new ResourceNotFoundException("Product", request.productId()));

		String field = String.valueOf(request.productId());
		String cartKey = cartKey(userId);

		// WHY read-modify-write here instead of HINCRBY directly: we need
		// the CURRENT quantity to validate against stock BEFORE
		// incrementing - HINCRBY would happily increment past available
		// stock with no chance to reject it first. For a learning cart
		// this simple approach is fine; a high-concurrency production
		// cart might use a Lua script for atomicity, similar in spirit to
		// the @Version optimistic locking used for Product stock.
		Object existingRaw = hashOps().get(cartKey, field);
		int existingQty = existingRaw != null ? Integer.parseInt(existingRaw.toString()) : 0;
		int newQty = existingQty + request.quantity();

		if (product.getStockQty() < newQty) {
			throw new BusinessRuleException("INSUFFICIENT_STOCK",
					"Not enough stock available for: " + product.getName());
		}

		hashOps().put(cartKey, field, String.valueOf(newQty));
		redisTemplate.expire(cartKey, CART_TTL); // refresh TTL on every mutation

		return getCart(userId);
	}

	@Override
	public CartResponse updateItemQuantity(Long userId, Long productId, int quantity) {
		if (quantity < 1) {
			throw new BusinessRuleException("INVALID_QUANTITY", "Quantity must be at least 1");
		}

		Product product = productRepository.findById(productId)
				.orElseThrow(() -> new ResourceNotFoundException("Product", productId));

		String cartKey = cartKey(userId);
		String field = String.valueOf(productId);

		if (!hashOps().hasKey(cartKey, field)) {
			throw new ResourceNotFoundException("CartItem", productId);
		}

		if (product.getStockQty() < quantity) {
			throw new BusinessRuleException("INSUFFICIENT_STOCK",
					"Not enough stock available for: " + product.getName());
		}

		hashOps().put(cartKey, field, String.valueOf(quantity));
		redisTemplate.expire(cartKey, CART_TTL);

		return getCart(userId);
	}

	@Override
	public CartResponse removeItem(Long userId, Long productId) {
		hashOps().delete(cartKey(userId), String.valueOf(productId));
		return getCart(userId);
	}

	@Override
	public void clearCart(Long userId) {
		redisTemplate.delete(cartKey(userId));
	}

	private CartResponse buildResponse(Map<Object, Object> rawItems) {
		if (rawItems.isEmpty()) {
			return new CartResponse(List.of(), BigDecimal.ZERO);
		}

		// WHY fetch all products in ONE query (findAllById) instead of
		// one findById() per cart item in a loop: this is the exact same
		// N+1 concern from Phase 2/3 - a cart with 10 items would
		// otherwise fire 10 separate SELECT statements instead of 1.
		List<Long> productIds = rawItems.keySet().stream().map(k -> Long.parseLong(k.toString()))
				.collect(Collectors.toList());

		Map<Long, Product> productsById = productRepository.findAllById(productIds).stream()
				.collect(Collectors.toMap(Product::getId, p -> p));

		List<CartItemResponse> items = rawItems.entrySet().stream().map(entry -> {
			Long productId = Long.parseLong(entry.getKey().toString());
			int quantity = Integer.parseInt(entry.getValue().toString());
			Product product = productsById.get(productId);

			// WHY a product might be missing here: it was deleted
			// from the catalog AFTER being added to someone's cart.
			// Rather than crash the whole cart view, skip that
			// stale entry gracefully - a good practice task is
			// making this self-healing by also removing it from
			// Redis when detected.
			if (product == null)
				return null;

			BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(quantity));
			return new CartItemResponse(product.getId(), product.getName(), product.getPrice(), quantity, lineTotal);
		}).filter(java.util.Objects::nonNull).collect(Collectors.toList());

		BigDecimal grandTotal = items.stream().map(CartItemResponse::lineTotal).reduce(BigDecimal.ZERO,
				BigDecimal::add);

		return new CartResponse(items, grandTotal);
	}
}
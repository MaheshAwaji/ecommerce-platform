package com.ecom.platform.cart.repository;

import com.ecom.platform.cart.entity.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

	// WHY @EntityGraph here: viewing a cart ALWAYS needs product details
	// (name, price) for every item - this is the textbook predictable
	// access pattern from the Phase 2 N+1 discussion.
	@EntityGraph(attributePaths = { "product" })
	List<CartItem> findByUserId(Long userId);

	Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

	void deleteByUserIdAndProductId(Long userId, Long productId);

	void deleteByUserId(Long userId);
}
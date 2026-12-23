package com.ecom.platform.cart.service;

import com.ecom.platform.cart.dto.CartItemRequest;
import com.ecom.platform.cart.dto.CartResponse;

public interface CartService {

	CartResponse getCart(Long userId);

	CartResponse addItem(Long userId, CartItemRequest request);

	CartResponse updateItemQuantity(Long userId, Long productId, int quantity);

	CartResponse removeItem(Long userId, Long productId);

	void clearCart(Long userId);
}
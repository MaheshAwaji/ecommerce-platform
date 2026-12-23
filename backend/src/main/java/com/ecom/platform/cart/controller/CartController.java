package com.ecom.platform.cart.controller;

import com.ecom.platform.auth.security.UserPrincipal;
import com.ecom.platform.cart.dto.CartItemRequest;
import com.ecom.platform.cart.dto.CartResponse;
import com.ecom.platform.cart.service.CartService;
import com.ecom.platform.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * WHY every method here uses @AuthenticationPrincipal, with NO userId path
 * variable anywhere: a cart is inherently "mine" - there's no legitimate
 * use case for viewing or modifying someone else's cart, not even for an
 * Admin. This is simpler than Order's "self or Admin" rule (Order history
 * is something an Admin might legitimately need to see for support).
 */
@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@Tag(name = "Cart", description = "Shopping cart management (MySQL-backed for now; Redis in Phase 6)")
public class CartController {

    private final CartService cartService;

    @GetMapping
    public ResponseEntity<ApiResponse<CartResponse>> getCart(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(cartService.getCart(principal.getId())));
    }

    @PostMapping("/items")
    public ResponseEntity<ApiResponse<CartResponse>> addItem(
            @AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.ok(
                ApiResponse.success(cartService.addItem(principal.getId(), request), "Item added to cart"));
    }

    @PutMapping("/items/{productId}")
    public ResponseEntity<ApiResponse<CartResponse>> updateQuantity(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable Long productId,
            @RequestParam @Min(1) int quantity) {
        return ResponseEntity.ok(ApiResponse.success(
                cartService.updateItemQuantity(principal.getId(), productId, quantity), "Cart updated"));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<ApiResponse<CartResponse>> removeItem(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable Long productId) {
        return ResponseEntity.ok(
                ApiResponse.success(cartService.removeItem(principal.getId(), productId), "Item removed"));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> clearCart(@AuthenticationPrincipal UserPrincipal principal) {
        cartService.clearCart(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(null, "Cart cleared"));
    }
}
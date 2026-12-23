package com.ecom.platform.order.controller;

import com.ecom.platform.auth.security.UserPrincipal;
import com.ecom.platform.common.response.ApiResponse;
import com.ecom.platform.common.response.PageResponse;
import com.ecom.platform.order.dto.OrderRequest;
import com.ecom.platform.order.dto.OrderResponse;
import com.ecom.platform.order.service.OrderService;
import com.ecom.platform.order.service.impl.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * WHY @AuthenticationPrincipal UserPrincipal now replaces the old
 * 
 * @RequestParam Long userId from Phase 3: the authenticated user's identity
 *               comes from the validated JWT (set by JwtAuthenticationFilter),
 *               not from a value the client can freely type into a request
 *               param. This closes the "place an order as any user by guessing
 *               their ID" hole that existed before Phase 4.
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Order placement and history")
public class OrderController {

	private final OrderService orderService;
	private final InvoiceService invoiceService;

	@PostMapping
	@Operation(summary = "Place a new order")
	public ResponseEntity<ApiResponse<OrderResponse>> placeOrder(@AuthenticationPrincipal UserPrincipal principal,
			@Valid @RequestBody OrderRequest request) {
		OrderResponse response = orderService.placeOrder(principal.getId(), request);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success(response, "Order placed successfully"));
	}

	@GetMapping("/{id}")
	public ResponseEntity<ApiResponse<OrderResponse>> getOrder(@PathVariable Long id) {
		return ResponseEntity.ok(ApiResponse.success(orderService.getOrderById(id)));
	}

	@GetMapping("/user/{userId}")
	@Operation(summary = "Get paginated order history for a user")
	@PreAuthorize("#userId == authentication.principal.id or hasRole('ADMIN')")
	public ResponseEntity<ApiResponse<PageResponse<OrderResponse>>> getOrderHistory(@PathVariable Long userId,
			@PageableDefault(size = 10, sort = "createdAt") Pageable pageable) {
		var page = orderService.getOrderHistory(userId, pageable);
		return ResponseEntity.ok(ApiResponse.success(PageResponse.from(page)));
	}

	@PostMapping("/{id}/cancel")
	public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(@PathVariable Long id) {
		return ResponseEntity.ok(ApiResponse.success(orderService.cancelOrder(id), "Order cancelled"));
	}

	@GetMapping("/{id}/invoice")
	@Operation(summary = "Download a PDF invoice for an order")
	public ResponseEntity<byte[]> downloadInvoice(@PathVariable Long id) {
		byte[] pdf = invoiceService.generateInvoice(id);
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=invoice-" + id + ".pdf")
				.contentType(MediaType.APPLICATION_PDF).body(pdf);
	}
}
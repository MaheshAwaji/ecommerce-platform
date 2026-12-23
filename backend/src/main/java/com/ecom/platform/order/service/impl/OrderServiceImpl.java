package com.ecom.platform.order.service.impl;

import com.ecom.platform.common.aop.Auditable;
import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.order.dto.*;
import com.ecom.platform.order.entity.Order;
import com.ecom.platform.order.entity.OrderItem;
import com.ecom.platform.order.entity.OrderStatus;
import com.ecom.platform.order.event.OrderEventProducer;
import com.ecom.platform.order.event.OrderPlacedEvent;
import com.ecom.platform.order.metrics.OrderMetrics;
import com.ecom.platform.order.repository.OrderRepository;
import com.ecom.platform.order.service.OrderService;
import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.repository.ProductRepository;
import com.ecom.platform.product.service.ProductService;
import com.ecom.platform.user.entity.User;
import com.ecom.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

	private final OrderRepository orderRepository;
	private final ProductRepository productRepository;
	private final ProductService productService;
	private final UserRepository userRepository;
	private final OrderEventProducer orderEventProducer;
	private final OrderMetrics orderMetrics;

	/**
	 * WHY the whole method is @Transactional: order creation touches THREE things
	 * that must succeed or fail together - (1) reading product price/stock, (2)
	 * decrementing stock, (3) saving the order. If step 3 fails after step 2
	 * succeeded, we'd have decremented stock for an order that was never actually
	 * created - a silent inventory leak. A single transaction boundary makes this
	 * atomic: any exception anywhere in this method rolls back ALL of it, including
	 * the stock decrement.
	 */
	@Override
	@Transactional
	public OrderResponse placeOrder(Long userId, OrderRequest request) {
		var timerSample = orderMetrics.startPlacementTimer();
		try {
			OrderResponse response = doPlaceOrder(userId, request);
			orderMetrics.recordOrderPlaced(response.totalAmount());
			return response;
		} catch (BusinessRuleException ex) {
			orderMetrics.recordOrderFailed(ex.getErrorCode());
			throw ex;
		} catch (Exception ex) {
			orderMetrics.recordOrderFailed("UNKNOWN");
			throw ex;
		} finally {
			// WHY stop the timer in a finally block regardless of
			// success/failure: we still want to know HOW LONG a failed
			// attempt took before it failed - a validation that fails
			// instantly vs. one that times out after 5 seconds waiting on
			// a lock are very different operational signals, both worth
			// capturing.
			orderMetrics.stopPlacementTimer(timerSample);
		}
	}

	private OrderResponse doPlaceOrder(Long userId, OrderRequest request) {
		User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User", userId));

		Order order = Order.builder().user(user).status(OrderStatus.PLACED).totalAmount(BigDecimal.ZERO).build();

		BigDecimal total = BigDecimal.ZERO;

		for (OrderItemRequest itemRequest : request.items()) {
			Product product = productRepository.findById(itemRequest.productId())
					.orElseThrow(() -> new ResourceNotFoundException("Product", itemRequest.productId()));

			// WHY check stock here too (in addition to inside decreaseStock):
			// gives a precise, product-named error message before we even
			// attempt the decrement - decreaseStock() is still the actual
			// enforcement point and race-condition guard via @Version.
			if (product.getStockQty() < itemRequest.quantity()) {
				throw new BusinessRuleException("INSUFFICIENT_STOCK",
						"Insufficient stock for product: " + product.getName());
			}

			// Price snapshot - captured NOW, at order time, per Phase 2 design.
			BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(itemRequest.quantity()));
			total = total.add(lineTotal);

			OrderItem orderItem = OrderItem.builder().product(product).quantity(itemRequest.quantity())
					.priceAtOrder(product.getPrice()).build();
			order.addItem(orderItem);

			// Concurrency-safe decrement - throws OptimisticLockException
			// (-> 409 via GlobalExceptionHandler) if another transaction
			// raced us on this exact product.
			productService.decreaseStock(itemRequest.productId(), itemRequest.quantity());
		}

		order.setTotalAmount(total);
		Order saved = orderRepository.save(order);

		// WHY publish the event AFTER save (not before, not instead of):
		// we only want to notify the world about an order that DEFINITELY
		// exists and was committed - publishing before save() risks
		// announcing an order that then fails to persist (e.g. a
		// downstream constraint violation), which would send a
		// confirmation email for something that never actually happened.
		orderEventProducer.publishOrderPlaced(
				new OrderPlacedEvent(saved.getId(), user.getId(), user.getEmail(), saved.getTotalAmount()));

		return toResponse(saved);
	}

	@Override
	@Transactional(readOnly = true)
	public OrderResponse getOrderById(Long orderId) {
		Order order = orderRepository.findWithDetailsById(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
		return toResponse(order);
	}

	@Override
	@Transactional(readOnly = true)
	public Page<OrderResponse> getOrderHistory(Long userId, Pageable pageable) {
		if (!userRepository.existsById(userId)) {
			throw new ResourceNotFoundException("User", userId);
		}
		return orderRepository.findByUserId(userId, pageable).map(this::toResponse);
	}

	@Override
	@Transactional
	@Auditable(action = "ORDER_CANCELLED")
	public OrderResponse cancelOrder(Long orderId) {
		Order order = orderRepository.findWithDetailsById(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

		// WHY restrict cancellation by status: once an order has shipped,
		// cancelling it is a logistics/refund problem, not a simple status
		// flip - state-machine enforcement, per the OrderStatus enum javadoc.
		if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
			throw new BusinessRuleException("ORDER_NOT_CANCELLABLE",
					"Cannot cancel an order that has already been shipped or delivered");
		}
		if (order.getStatus() == OrderStatus.CANCELLED) {
			throw new BusinessRuleException("ORDER_ALREADY_CANCELLED", "This order is already cancelled");
		}

		// Restore stock for every item - cancellation reverses the reservation
		for (OrderItem item : order.getOrderItems()) {
			Product product = item.getProduct();
			product.setStockQty(product.getStockQty() + item.getQuantity());
		}

		order.setStatus(OrderStatus.CANCELLED);
		orderMetrics.recordOrderCancelled();
		return toResponse(order);
	}

	private OrderResponse toResponse(Order order) {
		List<OrderItemResponse> items = order.getOrderItems().stream()
				.map(i -> new OrderItemResponse(i.getProduct().getId(), i.getProduct().getName(), i.getQuantity(),
						i.getPriceAtOrder(), i.getPriceAtOrder().multiply(BigDecimal.valueOf(i.getQuantity()))))
				.collect(Collectors.toList());

		return new OrderResponse(order.getId(), order.getUser().getId(), order.getStatus(), order.getTotalAmount(),
				items, order.getCreatedAt());
	}
}
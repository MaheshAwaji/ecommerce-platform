package com.ecom.platform.order.service;

import com.ecom.platform.order.dto.OrderRequest;
import com.ecom.platform.order.dto.OrderResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OrderService {

    OrderResponse placeOrder(Long userId, OrderRequest request);

    OrderResponse getOrderById(Long orderId);

    Page<OrderResponse> getOrderHistory(Long userId, Pageable pageable);

    OrderResponse cancelOrder(Long orderId);
}
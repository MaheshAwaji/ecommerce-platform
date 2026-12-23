package com.ecom.platform.payment.service;

import com.ecom.platform.payment.dto.PaymentRequest;
import com.ecom.platform.payment.dto.PaymentResponse;

public interface PaymentService {

    PaymentResponse processPayment(Long orderId, PaymentRequest request);

    PaymentResponse getPaymentByOrderId(Long orderId);
}
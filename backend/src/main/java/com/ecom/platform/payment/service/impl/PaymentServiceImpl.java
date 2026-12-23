package com.ecom.platform.payment.service.impl;

import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.order.entity.Order;
import com.ecom.platform.order.entity.OrderStatus;
import com.ecom.platform.order.repository.OrderRepository;
import com.ecom.platform.payment.dto.PaymentRequest;
import com.ecom.platform.payment.dto.PaymentResponse;
import com.ecom.platform.payment.entity.Payment;
import com.ecom.platform.payment.entity.PaymentStatus;
import com.ecom.platform.payment.repository.PaymentRepository;
import com.ecom.platform.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;

    /**
     * WHY this method is @Transactional and does BOTH the payment insert
     * AND the order status update: from the customer's perspective, "pay
     * for my order" is ONE atomic action. If the payment record saved but
     * the order status update failed, the order would be stuck showing
     * PLACED forever despite having a SUCCESS payment attached - a
     * confusing, inconsistent state. One transaction boundary prevents that.
     */
    @Override
    @Transactional
    public PaymentResponse processPayment(Long orderId, PaymentRequest request) {
        Order order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        // WHY reject if not PLACED: prevents double-payment (paying twice
        // for the same order) and prevents paying for an already-cancelled
        // order. This is state-machine enforcement, same principle as
        // OrderService.cancelOrder().
        if (order.getStatus() != OrderStatus.PLACED) {
            throw new BusinessRuleException("INVALID_ORDER_STATE",
                    "Payment can only be processed for orders in PLACED state. Current state: " + order.getStatus());
        }

        // WHY existsByOrderId as a belt-and-suspenders check even though
        // the uq_payments_order DB constraint already guarantees this:
        // gives a clean 409 with a clear message instead of a raw
        // DataIntegrityViolationException if this method is somehow called
        // twice concurrently for the same order.
        if (paymentRepository.existsByOrderId(orderId)) {
            throw new BusinessRuleException("PAYMENT_ALREADY_EXISTS",
                    "A payment has already been recorded for this order");
        }

        // MOCK GATEWAY: in a real integration, this is where you'd call
        // Stripe/Razorpay's API and branch on their response. Here we
        // simulate an always-successful payment and generate our own
        // idempotency reference (a real gateway would return one for you,
        // and you'd store THEIRS, not generate your own).
        Payment payment = Payment.builder()
                .order(order)
                .status(PaymentStatus.SUCCESS)
                .txnRef("TXN-" + UUID.randomUUID())
                .amount(order.getTotalAmount())
                .build();

        Payment saved = paymentRepository.save(payment);

        order.setStatus(OrderStatus.CONFIRMED); // dirty-checked, no explicit save() needed

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByOrderId(Long orderId) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment for order", orderId));
        return toResponse(payment);
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrder().getId(),
                payment.getStatus(),
                payment.getTxnRef(),
                payment.getAmount(),
                payment.getCreatedAt()
        );
    }
}
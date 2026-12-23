package com.ecom.platform.payment.controller;

import com.ecom.platform.common.response.ApiResponse;
import com.ecom.platform.payment.dto.PaymentRequest;
import com.ecom.platform.payment.dto.PaymentResponse;
import com.ecom.platform.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Mock payment processing (real gateway integration is a future phase)")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/{orderId}")
    @Operation(summary = "Process payment for an order (mock gateway - always succeeds)")
    public ResponseEntity<ApiResponse<PaymentResponse>> processPayment(
            @PathVariable Long orderId, @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.ok(
                ApiResponse.success(paymentService.processPayment(orderId, request), "Payment successful"));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<ApiResponse<PaymentResponse>> getPayment(@PathVariable Long orderId) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getPaymentByOrderId(orderId)));
    }
}
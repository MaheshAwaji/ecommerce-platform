package com.ecom.platform.notification.service;

public interface NotificationService {
    void sendOrderConfirmationEmail(String toEmail, Long orderId, String totalAmount);
}
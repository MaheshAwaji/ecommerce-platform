package com.ecom.platform.notification.service.impl;

import com.ecom.platform.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * WHY @Async on this method: sending an email involves a network call to
 * an SMTP server, which can take anywhere from milliseconds to several
 * seconds (or time out entirely if the mail server is slow/down). Without
 * @Async, whatever thread calls this method (here, the Kafka consumer
 * thread processing OrderPlacedEvent) would BLOCK for that entire
 * duration - @Async hands the work off to a separate thread pool
 * (configured via @EnableAsync + AsyncConfig) and returns immediately,
 * so message consumption keeps moving even if one email send is slow.
 */
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final JavaMailSender mailSender;

    @Override
    @Async
    public void sendOrderConfirmationEmail(String toEmail, Long orderId, String totalAmount) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(toEmail);
            message.setSubject("Order Confirmation - Order #" + orderId);
            message.setText("""
                    Thank you for your order!

                    Order ID: %d
                    Total: $%s

                    We'll notify you again once your order ships.

                    - ShopEase Team
                    """.formatted(orderId, totalAmount));

            mailSender.send(message);
            log.info("Order confirmation email sent to {} for order {}", toEmail, orderId);
        } catch (Exception ex) {
            // WHY catch broadly and just LOG here, never re-throw: this
            // runs on a Kafka listener thread (see OrderEventConsumer). If
            // email sending throws and we don't catch it, the Kafka
            // listener container would treat message processing as
            // FAILED and (depending on error-handling config) could retry
            // it indefinitely or send it to a dead-letter topic - neither
            // of which helps, since the order itself already succeeded.
            // A failed notification should never look like a failed order.
            log.error("Failed to send order confirmation email to {} for order {}: {}",
                    toEmail, orderId, ex.getMessage());
        }
    }
}
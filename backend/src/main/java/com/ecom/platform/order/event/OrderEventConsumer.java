package com.ecom.platform.order.event;

import com.ecom.platform.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * WHY this listener lives in the order.event package (not
 * notification.service): it's fundamentally about REACTING TO an order
 * event - the fact that its current only action is "send an email" is
 * almost incidental. Future order-triggered side effects (update search
 * index, notify a warehouse system, trigger analytics) would likely
 * become additional @KafkaListener methods or additional listeners on
 * this same topic, not additions to NotificationService itself.
 */
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    private final NotificationService notificationService;

    /**
     * WHY @KafkaListener needs no manual polling loop, offset management,
     * or deserialization code: Spring Kafka's listener container (wired
     * via KafkaConfig's ConcurrentKafkaListenerContainerFactory) handles
     * all of that - polling the topic, deserializing JSON back into
     * OrderPlacedEvent via the JsonDeserializer configured earlier, and
     * invoking this method once per message. This method body is ONLY
     * the actual business reaction to the event.
     */
    @KafkaListener(topics = "order-events", groupId = "ecommerce-notification-service")
    public void handleOrderPlaced(OrderPlacedEvent event) {
        log.info("Received OrderPlacedEvent for order {}", event.orderId());
        notificationService.sendOrderConfirmationEmail(
                event.userEmail(), event.orderId(), event.totalAmount().toString());
    }
}
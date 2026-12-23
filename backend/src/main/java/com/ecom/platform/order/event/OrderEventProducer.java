package com.ecom.platform.order.event;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderEventProducer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventProducer.class);
    private static final String TOPIC = "order-events";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * WHY use orderId as the Kafka MESSAGE KEY (first argument): messages
     * with the same key always land on the same partition, in order. If
     * we later publish MULTIPLE events per order (OrderPlaced,
     * OrderCancelled, OrderShipped), keying by orderId guarantees a
     * consumer processes them in the correct sequence - critical, since
     * processing "shipped" before "placed" would be nonsensical.
     */
    public void publishOrderPlaced(OrderPlacedEvent event) {
        log.info("Publishing OrderPlacedEvent for order {}", event.orderId());
        kafkaTemplate.send(TOPIC, String.valueOf(event.orderId()), event);
    }
}
package com.ecom.platform.order.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

/**
 * WHY wrap Micrometer calls in a dedicated class instead of injecting
 * MeterRegistry directly into OrderServiceImpl and calling
 * registry.counter(...).increment() inline: centralizes every METRIC
 * NAME and TAG in ONE place. If "orders.placed" needs to become
 * "orders_placed_total" later (e.g. to match Prometheus naming
 * conventions more strictly), only this file changes - not every call
 * site scattered across the service layer. It's the same "isolate the
 * volatile detail behind one seam" principle used for FileStorageService
 * (Phase 6) and CartService's Redis migration.
 */
@Component
public class OrderMetrics {

    private final Counter ordersPlacedCounter;
    private final Counter ordersCancelledCounter;
    private final Counter ordersFailedCounter;
    private final Timer orderPlacementTimer;
    private final MeterRegistry registry;

    public OrderMetrics(MeterRegistry registry) {
        this.registry = registry;

        // WHY Counter.builder(...).register(registry) at CONSTRUCTION
        // time (not created fresh on every call): Micrometer counters
        // are meant to be long-lived, reused objects - creating a new
        // one per call would mean each represents just ONE increment
        // instead of an accumulating total, defeating the entire purpose
        // of a counter metric.
        this.ordersPlacedCounter = Counter.builder("orders.placed")
                .description("Total number of orders successfully placed")
                .register(registry);

        this.ordersCancelledCounter = Counter.builder("orders.cancelled")
                .description("Total number of orders cancelled")
                .register(registry);

        this.ordersFailedCounter = Counter.builder("orders.failed")
                .description("Total number of order placement attempts that failed")
                .register(registry);

        this.orderPlacementTimer = Timer.builder("orders.placement.duration")
                .description("Time taken to process an order placement")
                .publishPercentileHistogram() // WHY: enables p50/p95/p99 queries in Grafana, same reasoning as the HTTP request histogram config above
                .register(registry);
    }

    public void recordOrderPlaced(BigDecimal amount) {
        ordersPlacedCounter.increment();
        // WHY a SEPARATE gauge-like metric for revenue, using
        // registry.counter with a "revenue" name and summing amounts,
        // rather than trying to encode dollar amounts INTO the counter
        // increment: Micrometer counters count discrete EVENTS (this
        // increments by 1 each time) - tracking a continuously
        // accumulating dollar total is a distinct metric with different
        // semantics, registered separately below.
        registry.counter("orders.revenue.total").increment(amount.doubleValue());
    }

    public void recordOrderCancelled() {
        ordersCancelledCounter.increment();
    }

    public void recordOrderFailed(String reason) {
        // WHY a TAG here (reason) instead of a separate counter per
        // failure type: tags let Prometheus/Grafana SLICE one metric by
        // dimension (e.g. "show me orders.failed broken down by reason")
        // without needing to predefine every possible failure category
        // as its own named metric ahead of time.
        registry.counter("orders.failed.by_reason", "reason", reason).increment();
    }

    /**
     * WHY return a Timer.Sample (not just call a method that wraps the
     * whole placeOrder logic): the CALLER (OrderServiceImpl) controls
     * exactly where timing starts and stops, without OrderMetrics needing
     * to know anything about order-placement business logic itself -
     * clean separation between "how to measure" and "what to measure."
     */
    public Timer.Sample startPlacementTimer() {
        return Timer.start(registry);
    }

    public void stopPlacementTimer(Timer.Sample sample) {
        sample.stop(orderPlacementTimer);
    }
}
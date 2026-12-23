package com.ecom.platform.product.scheduler;

import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * WHY @Scheduled is enough here (no external scheduler like Quartz):
 * Spring's built-in scheduling is sufficient for straightforward,
 * fixed-cadence jobs running within a SINGLE application instance. Quartz
 * (or a distributed scheduler) becomes necessary when you have MULTIPLE
 * instances of this app running (Phase 11 - Kubernetes with replicas) and
 * need to guarantee a job runs EXACTLY ONCE across the whole cluster, not
 * once per instance - @Scheduled alone would fire this job on every
 * running instance simultaneously, which is fine for a read-only alert
 * job like this one, but would be a real bug for something like "charge
 * subscriptions" that must not double-execute.
 */
@Component
@RequiredArgsConstructor
public class ScheduledTasks {

    private static final Logger log = LoggerFactory.getLogger(ScheduledTasks.class);
    private static final int LOW_STOCK_THRESHOLD = 10;

    private final ProductRepository productRepository;

    /**
     * WHY cron syntax ("0 0 8 * * *") instead of fixedRate/fixedDelay:
     * cron expresses WALL-CLOCK intent ("every day at 8am") which is what
     * a business actually wants for a daily report - fixedRate/fixedDelay
     * only express "every N milliseconds since the app started," which
     * drifts to a different time of day after every restart and doesn't
     * map to "run once each morning" at all.
     *
     * Cron fields: second minute hour day-of-month month day-of-week
     * "0 0 8 * * *" = second 0, minute 0, hour 8, every day = 8:00:00 AM daily.
     */
    @Scheduled(cron = "0 0 8 * * *")
    public void checkLowStockProducts() {
        log.info("Running scheduled low-stock check...");

        List<Product> lowStock = productRepository.findLowStockProducts(LOW_STOCK_THRESHOLD);

        if (lowStock.isEmpty()) {
            log.info("No low-stock products found.");
            return;
        }

        log.warn("LOW STOCK ALERT: {} product(s) at or below threshold of {}", lowStock.size(), LOW_STOCK_THRESHOLD);
        lowStock.forEach(p -> log.warn(" - {} (id={}): {} units remaining", p.getName(), p.getId(), p.getStockQty()));

        // NOTE: a real implementation would call NotificationService here
        // to email the admin/seller (reusing the Spring Mail wiring from
        // the Kafka module) rather than just logging - left as a practice
        // task below since it's a direct application of what we just built.
    }
}
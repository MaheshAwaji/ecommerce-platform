package com.ecom.platform.common.config;

import com.ecom.platform.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * WHY a CUSTOM health indicator, beyond Actuator's built-in DB/Redis/
 * Kafka checks (which come free just from having those dependencies on
 * the classpath): those built-in checks only answer "can I technically
 * CONNECT to this infrastructure?" - they say nothing about whether the
 * APPLICATION's actual business data is in a healthy state. A store with
 * zero products in the catalog is a real operational problem (probably a
 * failed data migration, or an empty new environment) even though every
 * infrastructure connection is perfectly healthy - this surfaces THAT
 * kind of business-level health signal, which generic infra checks can't.
 */
@Component("catalogHealth") // WHY a name here: this becomes the JSON key under health.components in the /actuator/health response
@RequiredArgsConstructor
public class CatalogHealthIndicator implements HealthIndicator {

    private final ProductRepository productRepository;

    @Override
    public Health health() {
        long productCount = productRepository.count();

        if (productCount == 0) {
            // WHY "down" (not a generic status) for an empty catalog: an
            // e-commerce site with zero sellable products is, from a
            // BUSINESS perspective, not actually serving its purpose -
            // this is a deliberate judgment call about what "unhealthy"
            // means for THIS specific application, not a generic
            // technical failure.
            return Health.down()
                    .withDetail("reason", "No products found in catalog")
                    .build();
        }

        return Health.up()
                .withDetail("productCount", productCount)
                .build();
    }
}
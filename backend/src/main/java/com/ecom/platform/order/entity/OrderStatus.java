package com.ecom.platform.order.entity;

/**
 * WHY an enum instead of a free-text status column with app-level validation:
 * The database CHECK constraint / Java enum together prevent an invalid status
 * like "SHPPED" (typo) from ever being persisted. State transition rules
 * (e.g. PLACED -> CONFIRMED -> SHIPPED -> DELIVERED, or -> CANCELLED) are
 * enforced in OrderService, not here - this enum only defines the valid set.
 */
public enum OrderStatus {
    PLACED,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}

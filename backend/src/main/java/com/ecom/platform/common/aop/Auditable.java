package com.ecom.platform.common.aop;

import java.lang.annotation.*;

/**
 * WHY a custom annotation + its own aspect, SEPARATE from LoggingAspect above:
 * LoggingAspect logs EVERYTHING uniformly (dev/debug visibility). Audit logging
 * is a DIFFERENT concern - a permanent, compliance-oriented record of "who did
 * what to which resource and when," typically only needed for a SUBSET of
 * operations (deletions, admin actions, payments) - not every read. Marking
 * specific methods with @Auditable lets us apply audit logging surgically
 * instead of firing on every getById() call.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {
	String action(); // e.g. "PRODUCT_DELETED", "ORDER_CANCELLED"
}
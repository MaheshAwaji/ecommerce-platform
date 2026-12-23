package com.ecom.platform.product.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * WHY a separate Request DTO instead of accepting the Product entity directly:
 * 1. Security: prevents "mass assignment" - a client could otherwise set
 *    server-controlled fields like `id`, `version`, or `createdAt` directly.
 * 2. Validation: entities shouldn't carry web-layer validation annotations.
 * 3. Decoupling: entity schema can evolve without breaking the API contract.
 *
 * Using a record - request DTOs are naturally immutable value objects.
 */
public record ProductRequest(

        @NotBlank(message = "Product name is required")
        @Size(max = 255, message = "Product name must not exceed 255 characters")
        String name,

        @Size(max = 5000, message = "Description must not exceed 5000 characters")
        String description,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Price must not be negative")
        @Digits(integer = 8, fraction = 2, message = "Price must have at most 2 decimal places")
        BigDecimal price,

        @NotNull(message = "Stock quantity is required")
        @Min(value = 0, message = "Stock quantity must not be negative")
        Integer stockQty,

        @NotNull(message = "Category ID is required")
        Long categoryId,

        List<@NotBlank(message = "Image URL must not be blank") String> imageUrls
) {
}

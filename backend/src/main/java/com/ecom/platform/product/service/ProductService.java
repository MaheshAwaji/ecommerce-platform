package com.ecom.platform.product.service;

import com.ecom.platform.product.dto.ProductRequest;
import com.ecom.platform.product.dto.ProductResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

/**
 * WHY interface + impl (not just a concrete @Service class):
 * 1. Testability - easy to mock ProductService in ProductController tests
 *    without a real implementation.
 * 2. Multiple implementations become possible later (e.g. a caching
 *    decorator, or swapping Elasticsearch-backed search in Phase 6
 *    without touching the controller).
 * 3. Enforces "program to interfaces, not implementations" (SOLID - DIP).
 */
public interface ProductService {

    ProductResponse createProduct(ProductRequest request);

    ProductResponse getProductById(Long id);

    Page<ProductResponse> searchProducts(String keyword, Long categoryId,
                                          BigDecimal minPrice, BigDecimal maxPrice,
                                          Pageable pageable);

    ProductResponse updateProduct(Long id, ProductRequest request);

    void deleteProduct(Long id);

    void decreaseStock(Long productId, int quantity);
}

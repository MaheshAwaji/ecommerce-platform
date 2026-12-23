package com.ecom.platform.product.repository;

import com.ecom.platform.product.entity.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * WHY extend JpaSpecificationExecutor: enables dynamic, composable WHERE
 * clauses (ProductSpecifications) for search/filter combos like
 * "category=5 AND price BETWEEN 100 AND 500 AND name LIKE '%phone%'"
 * without writing a @Query for every possible combination.
 */
public interface ProductRepository extends JpaRepository<Product, Long>,
        JpaSpecificationExecutor<Product> {

    /**
     * WHY @EntityGraph here: fetching a single product detail page always
     * needs category + images together - avoids N+1 for this specific,
     * predictable access pattern (see Phase 2 N+1 discussion).
     */
    @EntityGraph(attributePaths = {"category", "images"})
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findWithDetailsById(@Param("id") Long id);

    boolean existsByCategoryId(Long categoryId);

    // WHY a dedicated query method instead of filtering in Java after
    // findAll(): pushing the threshold comparison into SQL means only the
    // ACTUALLY low-stock rows are ever pulled into memory - critical for
    // a catalog with thousands of products, where "fetch everything, then
    // filter in Java" would be a real performance problem (same principle
    // as the AVG(rating) query from the Review module in Phase 3).
    @Query("SELECT p FROM Product p WHERE p.stockQty <= :threshold ORDER BY p.stockQty ASC")
    List<Product> findLowStockProducts(@Param("threshold") int threshold);

    // WHY exclude already-purchased products (idNotIn) at the QUERY
    // level rather than filtering the result in Java: recommending
    // something the user already bought is a poor recommendation by
    // definition - excluding it in SQL means we never even fetch rows
    // we'd throw away, and never have to remember to filter downstream.
    @Query("SELECT p FROM Product p WHERE p.category.id IN :categoryIds AND p.id NOT IN :excludeIds " +
           "AND p.stockQty > 0 ORDER BY p.createdAt DESC")
    List<Product> findCandidatesByCategoryIds(@Param("categoryIds") List<Long> categoryIds,
                                                @Param("excludeIds") List<Long> excludeIds,
                                                org.springframework.data.domain.Pageable pageable);

    @Query("SELECT p FROM Product p WHERE p.stockQty > 0 ORDER BY p.createdAt DESC")
    List<Product> findRecentInStock(org.springframework.data.domain.Pageable pageable);
}
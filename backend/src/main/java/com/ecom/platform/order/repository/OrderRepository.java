package com.ecom.platform.order.repository;

import com.ecom.platform.order.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

	/**
	 * WHY @EntityGraph + Pageable together is SAFE here (unlike JOIN FETCH +
	 * Pageable, which is unsafe - see Phase 2 N+1 discussion): @EntityGraph lets
	 * Hibernate apply pagination at the SQL level for the root entity (Order) while
	 * fetching orderItems separately via default_batch_fetch_size (configured in
	 * application.yml). JOIN FETCH would instead pull the full cartesian product
	 * into memory and paginate there - exactly the trap we're avoiding.
	 */
	@EntityGraph(attributePaths = { "orderItems", "orderItems.product" })
	@Query("SELECT o FROM Order o WHERE o.user.id = :userId ORDER BY o.createdAt DESC")
	Page<Order> findByUserId(@Param("userId") Long userId, Pageable pageable);

	@EntityGraph(attributePaths = { "orderItems", "orderItems.product", "user" })
	@Query("SELECT o FROM Order o WHERE o.id = :id")
	Optional<Order> findWithDetailsById(@Param("id") Long id);

	// WHY this query for the sales report specifically: reporting always
	// needs a bounded date range (you'd never generate a report over
	// "all orders ever" in a real system as data grows) - accepting
	// from/to as parameters keeps that constraint explicit at the query
	// level rather than trusting the caller to paginate sensibly.
	@EntityGraph(attributePaths = { "orderItems", "orderItems.product", "user" })
	@Query("SELECT o FROM Order o WHERE o.createdAt BETWEEN :from AND :to ORDER BY o.createdAt")
	List<Order> findByCreatedAtBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
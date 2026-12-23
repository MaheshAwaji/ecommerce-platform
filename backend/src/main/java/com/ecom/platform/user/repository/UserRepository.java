package com.ecom.platform.user.repository;

import com.ecom.platform.user.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

	boolean existsByEmail(String email);

	// WHY @EntityGraph here: login/auth (Phase 4) will call this on EVERY
	// authenticated request - roles must be loaded in the SAME query to
	// avoid a guaranteed N+1 on the hottest path in the entire application.
	@EntityGraph(attributePaths = { "roles" })
	Optional<User> findByEmail(String email);
}
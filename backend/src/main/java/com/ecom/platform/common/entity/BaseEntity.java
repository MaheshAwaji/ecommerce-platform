package com.ecom.platform.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * Shared audit columns for all entities.
 *
 * WHY: Avoids repeating createdAt/updatedAt boilerplate on every entity (DRY).
 * HOW: Spring Data JPA auditing (@CreatedDate/@LastModifiedDate) populates these
 *      automatically on persist/update via the AuditingEntityListener - no manual
 *      setter calls needed in service code.
 *
 * NOTE: Requires @EnableJpaAuditing on a @Configuration class (see JpaConfig).
 */
@Getter
@Setter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

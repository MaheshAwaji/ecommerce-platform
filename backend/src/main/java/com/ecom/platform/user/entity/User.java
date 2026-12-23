package com.ecom.platform.user.entity;

import com.ecom.platform.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

/**
 * WHY EAGER is NEVER used here for roles despite it being "just a small set":
 * Even small collections should default to LAZY. Eagerness should be an explicit,
 * query-time decision (via JOIN FETCH / EntityGraph), not baked into the entity -
 * baking it in means EVERY query that touches User also pays the join cost,
 * even ones that never need roles (e.g. listing user emails for an export).
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password; // BCrypt-hashed, never plaintext (Phase 4)

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    @Builder.Default
    private Set<Role> roles = new HashSet<>();

    // equals/hashCode intentionally NOT generated via Lombok for entities -
    // see common mistakes note in Phase 3 explanation. Using id-based equality only.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}

package com.ecom.platform.auth.entity;

import com.ecom.platform.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * WHY refresh tokens are persisted (hashed) while access tokens are NOT:
 * Access tokens are short-lived (15 min) and stateless by design - the
 * whole point of JWT is the server doesn't need to look anything up to
 * validate one, which is what makes them fast and horizontally scalable.
 * Refresh tokens live much longer (7 days), so we need the ability to
 * REVOKE them (logout, "log out of all devices", suspected theft) - which
 * is only possible if the server tracks them. We store a HASH of the
 * token, not the raw value, so a leaked database doesn't hand out valid
 * refresh tokens directly (same principle as password hashing).
 */
@Entity
@Table(name = "refresh_tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "token_hash", nullable = false, unique = true, length = 255)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    @Builder.Default
    private boolean revoked = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
package com.ecom.platform.auth.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.stream.Collectors;

/**
 * WHY only ACCESS tokens are created/validated as JWTs here (refresh
 * tokens are opaque random strings, hashed and stored - see AuthServiceImpl):
 * A JWT's whole value proposition is being self-contained and statelessly
 * verifiable - perfect for a short-lived (15 min) access token checked on
 * every request. A refresh token's job is different: it must be
 * REVOCABLE, which requires a database lookup anyway - so there's no
 * benefit to it being a JWT, and using a plain random token avoids
 * encoding user claims into a long-lived credential unnecessarily.
 */
@Component
public class JwtProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtProvider.class);

    private final SecretKey signingKey;
    private final long accessTokenExpiryMs;

    public JwtProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-token-expiry-ms}") long accessTokenExpiryMs) {
        // WHY hmacShaKeyFor and not just using the raw string bytes: this
        // validates the key meets the minimum length HS256 requires
        // (256 bits / 32 chars) and fails FAST at startup with a clear
        // error if the configured secret is too weak - rather than
        // failing mysteriously later when signing a token.
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes());
        this.accessTokenExpiryMs = accessTokenExpiryMs;
    }

    public String generateAccessToken(UserPrincipal principal) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessTokenExpiryMs);

        String roles = principal.getAuthorities().stream()
                .map(Object::toString)
                .collect(Collectors.joining(","));

        return Jwts.builder()
                .subject(principal.getUsername()) // email - the "who"
                .claim("userId", principal.getId())
                .claim("roles", roles)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public String getEmailFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    public Long getUserIdFromToken(String token) {
        return parseClaims(token).get("userId", Long.class);
    }

    /**
     * WHY return boolean instead of throwing from here: the caller
     * (JwtFilter) needs to distinguish "invalid token -> treat as
     * anonymous" from "valid token -> authenticate" without every possible
     * JWT exception type leaking into the filter's control flow. All the
     * exception-type nuance is swallowed and logged HERE, at the source.
     */
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (ExpiredJwtException ex) {
            log.debug("JWT expired: {}", ex.getMessage());
        } catch (SignatureException ex) {
            log.warn("JWT signature invalid - possible tampering attempt: {}", ex.getMessage());
        } catch (MalformedJwtException | UnsupportedJwtException | IllegalArgumentException ex) {
            log.debug("JWT invalid: {}", ex.getMessage());
        }
        return false;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
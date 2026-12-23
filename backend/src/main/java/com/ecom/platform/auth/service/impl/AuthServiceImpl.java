package com.ecom.platform.auth.service.impl;

import com.ecom.platform.auth.dto.AuthResponse;
import com.ecom.platform.auth.dto.LoginRequest;
import com.ecom.platform.auth.entity.RefreshToken;
import com.ecom.platform.auth.repository.RefreshTokenRepository;
import com.ecom.platform.auth.security.JwtProvider;
import com.ecom.platform.auth.security.UserPrincipal;
import com.ecom.platform.auth.service.AuthService;
import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.user.entity.User;
import com.ecom.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtProvider jwtProvider;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.access-token-expiry-ms}")
    private long accessTokenExpiryMs;

    @Value("${app.jwt.refresh-token-expiry-ms}")
    private long refreshTokenExpiryMs;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        } catch (BadCredentialsException ex) {
            throw new BusinessRuleException("INVALID_CREDENTIALS", "Invalid email or password");
        }

        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessRuleException("INVALID_CREDENTIALS", "Invalid email or password"));

        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtProvider.generateAccessToken(principal);
        String rawRefreshToken = issueRefreshToken(user);

        return new AuthResponse(accessToken, rawRefreshToken, "Bearer", accessTokenExpiryMs / 1000);
    }

    @Override
    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        String hash = hash(rawRefreshToken);

        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BusinessRuleException("INVALID_REFRESH_TOKEN", "Refresh token is invalid"));

        if (stored.isRevoked() || stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessRuleException("EXPIRED_REFRESH_TOKEN", "Refresh token has expired or was revoked. Please log in again.");
        }

        stored.setRevoked(true); // rotate: old token can never be used again

        User user = stored.getUser();
        UserPrincipal principal = new UserPrincipal(user);
        String newAccessToken = jwtProvider.generateAccessToken(principal);
        String newRawRefreshToken = issueRefreshToken(user);

        return new AuthResponse(newAccessToken, newRawRefreshToken, "Bearer", accessTokenExpiryMs / 1000);
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken) {
        String hash = hash(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(hash).ifPresent(t -> t.setRevoked(true));
    }

    private String issueRefreshToken(User user) {
        String rawToken = generateSecureRandomToken();
        RefreshToken entity = RefreshToken.builder()
                .user(user)
                .tokenHash(hash(rawToken))
                .expiresAt(LocalDateTime.now().plusNanos(refreshTokenExpiryMs * 1_000_000))
                .revoked(false)
                .build();
        refreshTokenRepository.save(entity);
        return rawToken;
    }

    private String generateSecureRandomToken() {
        byte[] bytes = new byte[64];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
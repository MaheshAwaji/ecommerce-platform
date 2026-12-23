package com.ecom.platform.common.config;

import com.ecom.platform.common.response.ApiError;
import com.ecom.platform.common.response.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * WHY in-memory (ConcurrentHashMap) instead of Redis right now: Redis
 * isn't wired into the project until Phase 6. This is a genuine
 * limitation, not just a placeholder - each app instance tracks its own
 * counts independently, so a client could get up to (limit x instance
 * count) requests through if you're running multiple instances behind a
 * load balancer. For a single-instance dev/learning setup this is
 * completely fine; production behind multiple instances needs a shared
 * store (Redis) so all instances agree on one count per client - a good
 * concrete example of why Phase 6 exists.
 *
 * WHY the auth endpoints get a MUCH stricter limit than the rest of the
 * API: /auth/login is a brute-force target - an attacker can script
 * thousands of password guesses per second against it. General API
 * endpoints need looser limits (legitimate users browsing/paginating
 * quickly) but login attempts should be aggressively throttled per IP.
 */
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;

    private static final int GENERAL_LIMIT_PER_MINUTE = 100;
    private static final int AUTH_LIMIT_PER_MINUTE = 10;
    private static final long WINDOW_MS = 60_000;

    private final ConcurrentHashMap<String, Window> buckets = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                     FilterChain filterChain) throws ServletException, IOException {

        String clientIp = resolveClientIp(request);
        boolean isAuthEndpoint = request.getRequestURI().startsWith("/api/v1/auth/");
        int limit = isAuthEndpoint ? AUTH_LIMIT_PER_MINUTE : GENERAL_LIMIT_PER_MINUTE;

        // WHY a separate bucket key per (IP + endpoint-category): a user
        // hammering the auth endpoint shouldn't burn through their general
        // API quota, and vice versa - these are different threat profiles
        // and deserve independent limits.
        String bucketKey = clientIp + (isAuthEndpoint ? ":auth" : ":general");

        Window window = buckets.computeIfAbsent(bucketKey, k -> new Window());

        if (!window.tryConsume(limit)) {
            response.setStatus(429); // 429 Too Many Requests
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            var body = ApiResponse.error("Rate limit exceeded",
                    List.of(new ApiError(null, "RATE_LIMITED", "Too many requests. Please try again later.")));
            response.getWriter().write(objectMapper.writeValueAsString(body));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        // WHY check X-Forwarded-For first: if this app sits behind a
        // reverse proxy / load balancer (which it will in any real
        // deployment - see Phase 10/11), request.getRemoteAddr() returns
        // the PROXY's IP for every single request, making per-client
        // rate limiting meaningless. X-Forwarded-For carries the original
        // client IP through the proxy chain.
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * Simple fixed-window counter: resets to zero every WINDOW_MS. Not as
     * smooth as a sliding-window or token-bucket algorithm (bursts right
     * at a window boundary can briefly allow ~2x the limit), but simple to
     * reason about and sufficient for this phase - a good practice task is
     * upgrading this to a proper token bucket (see below).
     */
    private static class Window {
        private volatile long windowStart = System.currentTimeMillis();
        private final AtomicInteger count = new AtomicInteger(0);

        synchronized boolean tryConsume(int limit) {
            long now = System.currentTimeMillis();
            if (now - windowStart >= WINDOW_MS) {
                windowStart = now;
                count.set(0);
            }
            return count.incrementAndGet() <= limit;
        }
    }
}
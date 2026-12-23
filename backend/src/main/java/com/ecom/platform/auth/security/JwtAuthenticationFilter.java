package com.ecom.platform.auth.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * WHY OncePerRequestFilter: guarantees this filter runs exactly once per
 * request even in complex dispatch scenarios (e.g. forwards/includes),
 * unlike a plain Filter which could execute multiple times.
 *
 * This runs on EVERY request, extracts the JWT, and - if valid - populates
 * Spring Security's SecurityContext so downstream code (@PreAuthorize,
 * @AuthenticationPrincipal) can see who's making the request. If the
 * token is missing or invalid, this filter does NOTHING (no exception) -
 * it just lets the request continue unauthenticated, and Spring Security's
 * authorization rules (configured in SecurityConfig) decide whether that's
 * acceptable for the specific endpoint being hit.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                     FilterChain filterChain) throws ServletException, IOException {

        String token = extractToken(request);

        if (StringUtils.hasText(token) && jwtProvider.validateToken(token)) {
            String email = jwtProvider.getEmailFromToken(token);

            // WHY load the user fresh from the DB rather than trusting
            // JWT claims alone: the JWT's "roles" claim reflects the
            // user's roles AT LOGIN TIME. If an admin revokes a user's
            // ROLE_SELLER five minutes into a 15-minute access token's
            // life, re-fetching UserDetails here (and elsewhere, e.g. on
            // refresh) is what limits the blast radius of stale
            // authorization - a deliberate tradeoff of JWT's statelessness.
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);

            var authentication = new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
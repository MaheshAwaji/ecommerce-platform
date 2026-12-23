package com.ecom.platform.auth.security;

import com.ecom.platform.common.config.RateLimitFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitFilter rateLimitFilter;
    private final AuthEntryPoint authEntryPoint;
    private final OAuth2AuthenticationSuccessHandler oAuth2SuccessHandler;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, CorsConfigurationSource corsConfigurationSource) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex.authenticationEntryPoint(authEntryPoint))

            /*
             * WHY these headers, beyond Spring Security's defaults
             * (X-Content-Type-Options, X-Frame-Options, X-XSS-Protection):
             *
             * HSTS: tells the BROWSER to only ever connect to this domain
             * over HTTPS for the next year, even if someone types
             * "http://" or clicks an old http:// link - this closes the
             * window for a man-in-the-middle SSL-stripping attack on
             * subsequent visits. It only has any effect once you're
             * actually served over HTTPS (Phase 10/11 with a real
             * certificate) - harmless to configure now.
             *
             * CSP: restricts which sources the BROWSER will load
             * scripts/styles/etc from when rendering responses from this
             * API (relevant mainly for Swagger UI itself, and defense in
             * depth if this API ever reflects any user content back as
             * HTML). "default-src 'self'" is a safe, restrictive starting
             * point - locks out any injected <script src="evil.com">.
             */
            .headers(headers -> headers
                    .httpStrictTransportSecurity(hsts -> hsts
                            .includeSubDomains(true)
                            .maxAgeInSeconds(31536000)) // 1 year
                    .contentSecurityPolicy(csp -> csp
                            .policyDirectives("default-src 'self'; frame-ancestors 'none'"))
                    .referrerPolicy(referrer -> referrer
                            .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
            )

            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/api/v1/auth/**").permitAll()
                    .requestMatchers("/api/v1/users/register").permitAll()
                    .requestMatchers("/swagger-ui/**", "/api-docs/**").permitAll()
                    .requestMatchers("/actuator/health").permitAll()
                    // WHY /actuator/prometheus and /actuator/metrics are
                    // ALSO permitAll here, not locked behind admin auth:
                    // Prometheus's scraper is a separate, non-browser
                    // process polling this endpoint every few seconds -
                    // it doesn't have a JWT and isn't a logged-in user.
                    // In a real production deployment, this endpoint
                    // would instead be protected at the NETWORK level
                    // (only reachable from inside the cluster, never
                    // exposed to the public internet) rather than via
                    // application-level auth - see Phase 11's Kubernetes
                    // NetworkPolicy for how that's actually enforced.
                    .requestMatchers("/actuator/prometheus", "/actuator/metrics/**", "/actuator/info").permitAll()
                    // OAuth2 redirect/callback endpoints - Spring Security
                    // handles these internally before our JWT filter would
                    // ever see a token, so they must stay public.
                    .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/products/**", "/api/v1/categories/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/reviews/**").permitAll()
                    .requestMatchers("/uploads/**").permitAll()
                    .anyRequest().authenticated()
            )

            // WHY oauth2Login() here even though the rest of the app is
            // stateless JWT: this activates Spring Security's OAuth2
            // "authorization code" flow support (redirect to
            // Google/GitHub, handle the callback, exchange the code for
            // user info) - AFTER which our OAuth2SuccessHandler takes over
            // and converts that into our own stateless JWT, so the
            // temporary OAuth2 session-based state doesn't leak into the
            // rest of the app's request handling.
            .oauth2Login(oauth2 -> oauth2.successHandler(oAuth2SuccessHandler))

            // WHY RateLimitFilter runs BEFORE JwtAuthenticationFilter:
            // rejecting an over-limit request should happen as early and
            // cheaply as possible - no reason to spend a JWT
            // parse/validate/DB-lookup cycle on a request we're about to
            // reject anyway.
            .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(jwtAuthenticationFilter, RateLimitFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }
}
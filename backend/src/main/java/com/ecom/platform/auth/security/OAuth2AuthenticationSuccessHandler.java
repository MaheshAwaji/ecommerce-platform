package com.ecom.platform.auth.security;

import com.ecom.platform.user.entity.Role;
import com.ecom.platform.user.entity.User;
import com.ecom.platform.user.repository.RoleRepository;
import com.ecom.platform.user.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

/**
 * WHY we issue OUR OWN JWT here instead of just relying on Spring
 * Security's OAuth2 session: the REST of this API is built around
 * stateless JWT auth (JwtAuthenticationFilter reading an Authorization
 * header) - if OAuth2 login instead left the user authenticated via a
 * server-side session/cookie, we'd have TWO different auth mechanisms
 * active depending on how someone logged in, which every other
 * controller and the React frontend would need to handle differently.
 * By minting our own JWT at the end of the OAuth2 dance, Google/GitHub
 * become just an alternative way to PROVE identity - the actual session
 * mechanism afterward is identical either way.
 */
@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final JwtProvider jwtProvider;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.oauth2.redirect-uri}")
    private String redirectUri;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                         Authentication authentication) throws IOException, ServletException {

        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        String email = extractEmail(oAuth2User);
        String name = extractName(oAuth2User, email);

        if (email == null) {
            // WHY fail loudly instead of silently using a placeholder
            // email: GitHub users with a private email and no "user:email"
            // scope granted will hit this. Silently generating a fake
            // email would create duplicate/unreachable accounts - better
            // to surface the problem clearly.
            response.sendRedirect(UriComponentsBuilder.fromUriString(redirectUri)
                    .queryParam("error", "email_not_available")
                    .build().toUriString());
            return;
        }

        // WHY find-or-create (never fail if the user already exists):
        // the SAME person might log in via Google today and GitHub next
        // week - we link both to one account via email match rather than
        // creating a duplicate user per provider.
        User user = userRepository.findByEmail(email).orElseGet(() -> createOAuthUser(email, name));

        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtProvider.generateAccessToken(principal);

        // WHY redirect with the token as a query param instead of
        // returning JSON: this handler fires at the end of a browser
        // REDIRECT flow (the whole point of OAuth2 authorization code
        // flow) - there's no way to hand a SPA a JSON body directly here.
        // The frontend's /oauth2/redirect route reads this param and
        // stores the token exactly like it would from a normal login call.
        // NOTE: refresh token issuance is intentionally left out of this
        // redirect for brevity - in production, prefer a short-lived
        // one-time exchange code here instead of the access token itself,
        // since URLs can end up in browser history/server logs.
        String targetUrl = UriComponentsBuilder.fromUriString(redirectUri)
                .queryParam("token", accessToken)
                .build().toUriString();

        response.sendRedirect(targetUrl);
    }

    private User createOAuthUser(String email, String name) {
        Role customerRole = roleRepository.findByName("ROLE_CUSTOMER")
                .orElseThrow(() -> new IllegalStateException("ROLE_CUSTOMER not seeded"));

        // WHY set an unusable random password instead of leaving it null:
        // the `password` column is NOT NULL (Phase 2 schema), and this
        // user should never be able to log in via the regular
        // email+password flow anyway - the random, never-communicated,
        // BCrypt-hashed value makes that path cryptographically impossible
        // rather than relying on application logic alone to block it.
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        String unusablePassword = passwordEncoder.encode(Base64.getEncoder().encodeToString(randomBytes));

        User user = User.builder()
                .email(email)
                .password(unusablePassword)
                .name(name)
                .enabled(true)
                .roles(Set.of(customerRole))
                .build();

        return userRepository.save(user);
    }

    private String extractEmail(OAuth2User oAuth2User) {
        Object email = oAuth2User.getAttribute("email");
        return email != null ? email.toString() : null;
    }

    private String extractName(OAuth2User oAuth2User, String fallbackEmail) {
        Object name = oAuth2User.getAttribute("name");
        if (name != null) return name.toString();
        Object login = oAuth2User.getAttribute("login"); // GitHub's username field
        if (login != null) return login.toString();
        return fallbackEmail; // last resort
    }
}
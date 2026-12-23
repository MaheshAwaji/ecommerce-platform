package com.ecom.platform.auth.security;

import com.ecom.platform.user.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.stream.Collectors;

/**
 * WHY a separate wrapper class instead of making User itself implement
 * UserDetails: keeps Spring Security's contract (getAuthorities,
 * isAccountNonExpired, etc.) OUT of the domain entity. User is a JPA
 * entity representing domain data; UserPrincipal is an adapter for the
 * security framework. Mixing the two would leak a framework-specific
 * interface into your persistence model - if you ever swap auth
 * frameworks, User stays untouched.
 */
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final String password;
    private final boolean enabled;
    private final Collection<? extends GrantedAuthority> authorities;

    public UserPrincipal(User user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.password = user.getPassword();
        this.enabled = user.isEnabled();
        // WHY roles map directly to Spring Security "authorities": role
        // names are already stored as "ROLE_CUSTOMER", "ROLE_ADMIN" etc,
        // matching Spring Security's convention exactly - hasRole("ADMIN")
        // internally checks for authority "ROLE_ADMIN".
        this.authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority(role.getName()))
                .collect(Collectors.toList());
    }

    public Long getId() {
        return id;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
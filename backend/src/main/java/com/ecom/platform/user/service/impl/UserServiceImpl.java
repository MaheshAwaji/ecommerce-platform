package com.ecom.platform.user.service.impl;

import com.ecom.platform.common.exception.DuplicateResourceException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.user.dto.UserRegisterRequest;
import com.ecom.platform.user.dto.UserResponse;
import com.ecom.platform.user.entity.Role;
import com.ecom.platform.user.entity.User;
import com.ecom.platform.user.repository.RoleRepository;
import com.ecom.platform.user.repository.UserRepository;
import com.ecom.platform.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserResponse register(UserRegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("An account with this email already exists");
        }

        Role customerRole = roleRepository.findByName("ROLE_CUSTOMER")
                .orElseThrow(() -> new IllegalStateException(
                        "ROLE_CUSTOMER not seeded - check V1__init_schema.sql"));

        User user = User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password())) // NEVER store plaintext
                .name(request.name())
                .enabled(true)
                .roles(Set.of(customerRole))
                .build();

        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
        return toResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", email));
        return toResponse(user);
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.isEnabled(),
                user.getRoles().stream().map(Role::getName).collect(Collectors.toSet()),
                user.getCreatedAt()
        );
    }
}
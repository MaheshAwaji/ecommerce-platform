package com.ecom.platform.auth.security;

import com.ecom.platform.user.entity.User;
import com.ecom.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

	private final UserRepository userRepository;

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		// WHY findByEmail (with its @EntityGraph on roles from Phase 3)
		// matters MOST here: this method runs on EVERY authenticated
		// request via JwtFilter - if roles weren't eagerly fetched here,
		// this would be the single most impactful N+1 query in the entire
		// application, since it fires on every single API call.
		User user = userRepository.findByEmail(email)
				.orElseThrow(() -> new UsernameNotFoundException("No user found with email: " + email));
		return new UserPrincipal(user);
	}
}
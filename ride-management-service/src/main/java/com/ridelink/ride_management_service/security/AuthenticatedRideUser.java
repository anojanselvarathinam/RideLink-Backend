package com.ridelink.ride_management_service.security;

import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class AuthenticatedRideUser {

	public String accountId() {
		return jwt()
			.map(jwt -> jwt.getClaimAsString("accountId"))
			.filter(value -> !value.isBlank())
			.orElseThrow(() -> new AccessDeniedException("Authenticated JWT is missing accountId"));
	}

	public boolean hasRole(String role) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getAuthorities()
			.stream()
			.anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role));
	}

	private Optional<Jwt> jwt() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
			return Optional.empty();
		}
		return Optional.of(jwt);
	}
}

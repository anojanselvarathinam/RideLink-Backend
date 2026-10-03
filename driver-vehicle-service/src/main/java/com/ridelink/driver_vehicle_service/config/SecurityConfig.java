package com.ridelink.driver_vehicle_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

/**
 * JWT (HS256) resource-server security - stateless, no sessions, CSRF off.
 *
 * Token contract (issued by account-service after login):
 * <pre>
 * header  { "alg": "HS256", "typ": "JWT" }
 * payload { "sub": "&lt;email&gt;",
 *           "accountId": "&lt;userId&gt;",
 *           "role":  "PASSENGER" | "DRIVER" | "ADMIN",
 *           "iat": &lt;epoch-seconds&gt;, "exp": &lt;epoch-seconds&gt; }
 * </pre>
 *
 * The signing secret is read ONLY from the environment variable JWT_SECRET
 * and is never stored in the repository. The service fails fast at startup
 * without it. A Base64 value is decoded to its raw bytes first - the same
 * derivation account-service applies - so the SAME configured secret yields
 * the SAME signing key in both services.
 *
 * RBAC rules:
 * <pre>
 * POST /api/drivers              -> DRIVER, ADMIN  (driver self-registration)
 * GET  /api/drivers/**           -> any authenticated role
 * PATCH /api/drivers/**          -> DRIVER, ADMIN  (update own availability/location)
 * DELETE /api/drivers/{id}       -> ADMIN
 * Swagger UI / OpenAPI docs      -> public
 * </pre>
 */
@Configuration
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityErrorHandlers securityErrorHandlers)
			throws Exception {
		http
			.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/drivers")
					.hasAnyRole("DRIVER", "ADMIN")
				.requestMatchers(HttpMethod.PATCH, "/api/drivers/**")
					.hasAnyRole("DRIVER", "ADMIN")
				.requestMatchers(HttpMethod.DELETE, "/api/drivers/**")
					.hasRole("ADMIN")
				.anyRequest().authenticated())
			.oauth2ResourceServer(oauth2 -> oauth2
				.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
				.authenticationEntryPoint(securityErrorHandlers)
				.accessDeniedHandler(securityErrorHandlers));
		return http.build();
	}

	@Bean
	JwtDecoder jwtDecoder(@Value("${JWT_SECRET}") String secret) {
		byte[] key = decodeKey(secret);
		if (key.length < 32) {
			throw new IllegalStateException(
				"JWT_SECRET must resolve to at least 32 bytes for HS256 (got " + key.length + ")");
		}
		return NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256")).build();
	}

	static byte[] decodeKey(String secret) {
		try {
			return Base64.getDecoder().decode(secret);
		} catch (IllegalArgumentException notBase64) {
			return secret.getBytes(StandardCharsets.UTF_8);
		}
	}

	JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(jwt -> {
			List<String> roles = jwt.getClaimAsStringList("roles");
			if (roles == null || roles.isEmpty()) {
				String singleRole = jwt.getClaimAsString("role");
				roles = (singleRole == null || singleRole.isBlank()) ? List.of() : List.of(singleRole);
			}
			return roles.stream()
				.map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
				.toList();
		});
		return converter;
	}
}

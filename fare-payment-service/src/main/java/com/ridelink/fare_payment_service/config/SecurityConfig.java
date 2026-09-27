package com.ridelink.fare_payment_service.config;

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
 * payload { "sub": "&lt;userId&gt;",
 *           "role":  "PASSENGER" | "DRIVER" | "ADMIN",
 *           "roles": ["PASSENGER" | "DRIVER" | "ADMIN", ...],
 *           "iat": &lt;epoch-seconds&gt;, "exp": &lt;epoch-seconds&gt; }
 * </pre>
 * account-service issues a single "role" string claim; the "roles" array
 * claim (our documented contract, also produced by the e2e harness) is
 * accepted as well - see jwtAuthenticationConverter.
 * The signing secret is read ONLY from the environment variable
 * RIDELINK_JWT_SECRET and is never stored in the repository (brief 6.3).
 * The service fails fast at startup without it. A Base64 value is decoded to
 * its raw bytes first - the same derivation account-service applies to its
 * JWT_SECRET - so the SAME configured secret yields the SAME signing key in
 * both services; any value that is not valid Base64 is used as raw UTF-8
 * bytes. Either way the derived key must be at least 32 bytes.
 *
 * RBAC rules:
 * <pre>
 * POST /fares/estimate      -> PASSENGER, DRIVER, ADMIN  (quoting a price)
 * POST /fares/{id}/finalize -> DRIVER, ADMIN             (driver/ops confirms the final fare)
 * POST /payments            -> PASSENGER, ADMIN          (the passenger pays)
 * all other endpoints (reads) -> any authenticated role
 * Swagger UI / OpenAPI docs    -> public (keeps the API discoverable)
 * </pre>
 * Receipts have NO creation endpoint: they are issued automatically by a
 * successful payment, so they cannot be forged manually.
 * Missing/invalid/expired/wrongly-signed tokens -> 401, wrong role -> 403,
 * both with the same uniform error body as the rest of the API
 * (see SecurityErrorHandlers).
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
				.requestMatchers(HttpMethod.POST, "/fares/estimate")
					.hasAnyRole("PASSENGER", "DRIVER", "ADMIN")
				.requestMatchers(HttpMethod.POST, "/fares/*/finalize")
					.hasAnyRole("DRIVER", "ADMIN")
				.requestMatchers(HttpMethod.POST, "/payments")
					.hasAnyRole("PASSENGER", "ADMIN")
				.anyRequest().authenticated())
			.oauth2ResourceServer(oauth2 -> oauth2
				.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
				.authenticationEntryPoint(securityErrorHandlers)
				.accessDeniedHandler(securityErrorHandlers));
		return http.build();
	}

	/**
	 * Verifies HS256 signatures with the shared secret from the environment.
	 * Expiration (exp) and not-before (iat/nbf) are validated by default.
	 *
	 * @throws IllegalStateException when the secret is missing (unresolved
	 *         placeholder) or the derived key is shorter than 32 bytes
	 */
	@Bean
	JwtDecoder jwtDecoder(@Value("${RIDELINK_JWT_SECRET}") String secret) {
		byte[] key = decodeKey(secret);
		if (key.length < 32) {
			throw new IllegalStateException(
				"RIDELINK_JWT_SECRET must resolve to at least 32 bytes for HS256 (got " + key.length + ")");
		}
		return NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256")).build();
	}

	/**
	 * Key derivation shared with account-service (the token issuer): a Base64
	 * secret is decoded to its raw bytes - they always Base64-decode their
	 * JWT_SECRET - while a value that is not valid Base64 falls back to its
	 * raw UTF-8 bytes. Both services therefore derive the SAME signing key
	 * from the SAME configured value.
	 */
	static byte[] decodeKey(String secret) {
		try {
			return Base64.getDecoder().decode(secret);
		} catch (IllegalArgumentException notBase64) {
			return secret.getBytes(StandardCharsets.UTF_8);
		}
	}

	/**
	 * Maps the issuer's role claim to Spring Security ROLE_* authorities.
	 * Accepts account-service's single "role" string claim as well as the
	 * "roles" array claim (our documented contract / e2e harness); when both
	 * are present the array wins. A token with neither claim is still
	 * authenticated but carries no authorities (read-only access).
	 */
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

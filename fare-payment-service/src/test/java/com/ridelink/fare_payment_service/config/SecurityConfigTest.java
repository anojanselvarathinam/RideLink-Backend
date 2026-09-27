package com.ridelink.fare_payment_service.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the cross-service JWT contract in {@link SecurityConfig}:
 *
 * <ul>
 *   <li>secret derivation must produce the SAME key account-service uses
 *       (Base64 decode, raw UTF-8 fallback) - otherwise every token from the
 *       issuer fails with 401 invalid signature;</li>
 *   <li>BOTH role claim shapes must map to ROLE_* authorities - account's
 *       single "role" string and our documented "roles" array - otherwise the
 *       issuer's tokens would authenticate with zero roles and get 403 on
 *       every RBAC endpoint.</li>
 * </ul>
 */
class SecurityConfigTest {

	/** A Base64-encoded 32-byte key, exactly like account-service decodes JWT_SECRET. */
	private static final String BASE64_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

	/** >= 32 bytes but NOT valid Base64 ('!' and '-' are outside the alphabet). */
	private static final String RAW_SECRET = "raw-secret-raw-secret-raw-secret-32b!";

	private final SecurityConfig securityConfig = new SecurityConfig();

	// --- secret derivation / decoder ---

	@Test
	void jwtDecoder_base64Secret_acceptsTokenSignedWithDecodedKey() {
		byte[] decodedKey = Base64.getDecoder().decode(BASE64_SECRET);
		String token = signWith(decodedKey, claimsWithRoles(List.of("PASSENGER")));

		Jwt jwt = securityConfig.jwtDecoder(BASE64_SECRET).decode(token);

		assertEquals("user@test", jwt.getSubject());
		assertEquals(List.of("PASSENGER"), jwt.getClaimAsStringList("roles"));
	}

	@Test
	void jwtDecoder_nonBase64Secret_fallsBackToRawUtf8Bytes() {
		byte[] rawKey = RAW_SECRET.getBytes(StandardCharsets.UTF_8);
		String token = signWith(rawKey, claimsWithRoles(List.of("DRIVER")));

		Jwt jwt = securityConfig.jwtDecoder(RAW_SECRET).decode(token);

		assertEquals("user@test", jwt.getSubject());
	}

	@Test
	void jwtDecoder_keyShorterThan32Bytes_failsFastAtStartup() {
		String shortKey = Base64.getEncoder().encodeToString("short".getBytes(StandardCharsets.UTF_8));

		IllegalStateException exception = assertThrows(IllegalStateException.class,
			() -> securityConfig.jwtDecoder(shortKey));

		assertTrue(exception.getMessage().contains("32 bytes"), exception.getMessage());
	}

	// --- role claim mapping (account-issued tokens) ---

	@Test
	void converter_singleRoleClaim_mapsMatchingAuthority() {
		// account-service issues: { "sub": "...", "role": "DRIVER", ... }
		Jwt jwt = tokenWithClaims(Map.of("sub", "user@test", "role", "DRIVER"));

		assertEquals(List.of("ROLE_DRIVER"), authoritiesOf(jwt));
	}

	@Test
	void converter_rolesArrayClaim_mapsAllAuthorities() {
		// documented contract / e2e harness: { "roles": ["DRIVER", "ADMIN"] }
		Jwt jwt = tokenWithClaims(Map.of("sub", "user@test", "roles", List.of("DRIVER", "ADMIN")));

		assertEquals(Set.of("ROLE_DRIVER", "ROLE_ADMIN"), new HashSet<>(authoritiesOf(jwt)));
	}

	@Test
	void converter_bothRoleClaimsPresent_rolesArrayWins() {
		Jwt jwt = tokenWithClaims(
			Map.of("sub", "user@test", "role", "PASSENGER", "roles", List.of("ADMIN")));

		assertEquals(List.of("ROLE_ADMIN"), authoritiesOf(jwt));
	}

	@Test
	void converter_noRoleClaim_authenticatedButNoAuthorities() {
		// read endpoints stay reachable (authenticated), RBAC endpoints get 403
		Jwt jwt = tokenWithClaims(Map.of("sub", "user@test"));

		assertTrue(authoritiesOf(jwt).isEmpty());
	}

	// --- helpers ---

	/** Signs claims with HS256 using the given raw key bytes (the issuer's signing behaviour). */
	private String signWith(byte[] key, JWTClaimsSet claims) {
		try {
			SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
			jwt.sign(new MACSigner(key));
			return jwt.serialize();
		} catch (Exception e) {
			throw new IllegalStateException("could not sign test token", e);
		}
	}

	private JWTClaimsSet claimsWithRoles(List<String> roles) {
		Instant now = Instant.now();
		return new JWTClaimsSet.Builder()
			.subject("user@test")
			.issueTime(Date.from(now))
			.expirationTime(Date.from(now.plusSeconds(300)))
			.claim("roles", roles)
			.build();
	}

	/** Builds the Jwt object Spring Security hands to the authorities converter. */
	private Jwt tokenWithClaims(Map<String, Object> claims) {
		return new Jwt("test-token", Instant.now(), Instant.now().plusSeconds(300),
			Map.<String, Object>of("alg", "HS256"), claims);
	}

	private List<String> authoritiesOf(Jwt jwt) {
		// Spring Security 7 automatically appends a FACTOR_BEARER authority to
		// every bearer-token authentication; RBAC only cares about ROLE_*.
		return securityConfig.jwtAuthenticationConverter().convert(jwt).getAuthorities().stream()
			.map(GrantedAuthority::getAuthority)
			.filter(authority -> authority.startsWith("ROLE_"))
			.toList();
	}
}

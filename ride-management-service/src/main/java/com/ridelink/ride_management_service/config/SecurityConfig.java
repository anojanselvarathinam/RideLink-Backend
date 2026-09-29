package com.ridelink.ride_management_service.config;

import java.time.Instant;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

@Configuration
public class SecurityConfig {

	@Bean
	public SecurityFilterChain securityFilterChain(
		HttpSecurity http,
		Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter
	) throws Exception {
		return http
			.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.exceptionHandling(exceptions -> exceptions
				.authenticationEntryPoint((request, response, exception) ->
					writeError(response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Missing or invalid bearer token", request))
				.accessDeniedHandler((request, response, exception) ->
					writeError(response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access is denied", request))
			)
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/error").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/rides").hasRole("PASSENGER")
				.requestMatchers(HttpMethod.GET, "/api/rides", "/api/rides/{rideId}", "/rides/{rideId}").authenticated()
				.requestMatchers(HttpMethod.PATCH, "/api/rides/{rideId}/assign-driver").hasRole("ADMIN")
				.requestMatchers(HttpMethod.PATCH, "/api/rides/{rideId}/accept").hasRole("DRIVER")
				.requestMatchers(HttpMethod.PATCH, "/api/rides/{rideId}/start").hasRole("DRIVER")
				.requestMatchers(HttpMethod.PATCH, "/api/rides/{rideId}/complete").hasRole("DRIVER")
				.requestMatchers(HttpMethod.PATCH, "/api/rides/{rideId}/cancel").hasAnyRole("PASSENGER", "ADMIN")
				.anyRequest().denyAll()
			)
			.oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
			.build();
	}

	@Bean
	public JwtDecoder jwtDecoder(RideJwtProperties properties) {
		String secret = properties.secret();
		if (!StringUtils.hasText(secret)) {
			throw new IllegalStateException("RIDELINK_JWT_SECRET must be configured for Ride Management JWT validation");
		}
		byte[] decodedSecret = java.util.Base64.getDecoder().decode(secret);
		if (decodedSecret.length < 32) {
			throw new IllegalStateException("RIDELINK_JWT_SECRET must decode to at least 32 bytes");
		}
		SecretKey key = new SecretKeySpec(decodedSecret, "HmacSHA256");
		return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
	}

	@Bean
	public Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter() {
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(jwt -> {
			String role = jwt.getClaimAsString("role");
			if (!StringUtils.hasText(role)) {
				return List.of();
			}
			return List.of(new SimpleGrantedAuthority("ROLE_" + role));
		});
		return converter;
	}

	private static void writeError(
		HttpServletResponse response,
		HttpStatus status,
		String error,
		String message,
		HttpServletRequest request
	) throws java.io.IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getWriter().write("""
			{"timestamp":"%s","status":%d,"error":"%s","message":"%s","path":"%s"}
			""".formatted(Instant.now(), status.value(), error, message, request.getRequestURI()));
	}
}

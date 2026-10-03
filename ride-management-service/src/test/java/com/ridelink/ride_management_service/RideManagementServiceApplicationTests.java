package com.ridelink.ride_management_service;

import com.ridelink.ride_management_service.repository.RideRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.security.SecureRandom;
import java.util.Base64;

@ActiveProfiles("test")
@SpringBootTest
class RideManagementServiceApplicationTests {

	@MockitoBean
	private RideRepository rideRepository;

	@MockitoBean(name = "mongoMappingContext")
	private MongoMappingContext mongoMappingContext;

	/**
	 * Supplies a RANDOM HS256 signing secret to the test context so that
	 * {@code mvn test} (and the CI pipeline) pass WITHOUT any environment
	 * variable being set and WITHOUT committing a secret to the repository
	 * (brief 6.3). The running application still requires the real
	 * JWT_SECRET environment variable at startup (fail-fast).
	 */
	@DynamicPropertySource
	static void jwtSecret(DynamicPropertyRegistry registry) {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		registry.add("JWT_SECRET", () -> Base64.getEncoder().encodeToString(key));
	}

	@Test
	void contextLoads() {
	}

}

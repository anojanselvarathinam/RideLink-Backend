package com.ridelink.ride_management_service.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.ridelink.ride_management_service.entity.Ride;
import com.ridelink.ride_management_service.entity.RideLocation;
import com.ridelink.ride_management_service.entity.RideStatus;
import com.ridelink.ride_management_service.repository.RideRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class RideSecurityIntegrationTest {

	private static final String TEST_SECRET = "test-only-secret-must-never-be-used-in-prod";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private RideRepository rideRepository;

	@MockitoBean(name = "mongoMappingContext")
	private MongoMappingContext mongoMappingContext;

	@Test
	void noJwtOnCreateRideReturnsUnauthorized() throws Exception {
		mockMvc.perform(post("/api/rides")
				.contentType(MediaType.APPLICATION_JSON)
				.content(createRideJson("P001")))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void invalidJwtReturnsUnauthorized() throws Exception {
		mockMvc.perform(post("/api/rides")
				.header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-jwt")
				.contentType(MediaType.APPLICATION_JSON)
				.content(createRideJson("P001")))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void passengerValidTokenCreatesOwnRide() throws Exception {
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> {
			Ride ride = invocation.getArgument(0);
			ride.setId("ride-1");
			return ride;
		});

		mockMvc.perform(post("/api/rides")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(createRideJson("P001")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").value("ride-1"))
			.andExpect(jsonPath("$.passengerId").value("P001"));
	}

	@Test
	void passengerTokenCreatingRideForAnotherAccountReturnsForbidden() throws Exception {
		mockMvc.perform(post("/api/rides")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(createRideJson("P999")))
			.andExpect(status().isForbidden());
	}

	@Test
	void passengerTokenWithoutAccountIdReturnsForbidden() throws Exception {
		mockMvc.perform(post("/api/rides")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", null))
				.contentType(MediaType.APPLICATION_JSON)
				.content(createRideJson("P001")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error").value("FORBIDDEN"));
	}

	@Test
	void driverCreatingRideReturnsForbidden() throws Exception {
		mockMvc.perform(post("/api/rides")
				.header(HttpHeaders.AUTHORIZATION, bearer("DRIVER", "A001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(createRideJson("P001")))
			.andExpect(status().isForbidden());
	}

	@Test
	void passengerAssignDriverReturnsForbidden() throws Exception {
		mockMvc.perform(patch("/api/rides/ride-1/assign-driver")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"driverId\":\"D001\"}"))
			.andExpect(status().isForbidden());
	}

	@Test
	void adminAssignDriverReturnsSuccess() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		mockMvc.perform(patch("/api/rides/ride-1/assign-driver")
				.header(HttpHeaders.AUTHORIZATION, bearer("ADMIN", "A001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"driverId\":\"D001\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ASSIGNED"));
	}

	@Test
	void driverAcceptReturnsSuccess() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", "D001", RideStatus.ASSIGNED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		mockMvc.perform(patch("/api/rides/ride-1/accept")
				.header(HttpHeaders.AUTHORIZATION, bearer("DRIVER", "A001")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ACCEPTED"));
	}

	@Test
	void passengerAcceptReturnsForbidden() throws Exception {
		mockMvc.perform(patch("/api/rides/ride-1/accept")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001")))
			.andExpect(status().isForbidden());
	}

	@Test
	void driverStartReturnsSuccess() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", "D001", RideStatus.ACCEPTED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		mockMvc.perform(patch("/api/rides/ride-1/start")
				.header(HttpHeaders.AUTHORIZATION, bearer("DRIVER", "A001")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("IN_PROGRESS"));
	}

	@Test
	void passengerStartReturnsForbidden() throws Exception {
		mockMvc.perform(patch("/api/rides/ride-1/start")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001")))
			.andExpect(status().isForbidden());
	}

	@Test
	void driverCompleteReturnsSuccess() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", "D001", RideStatus.IN_PROGRESS)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		mockMvc.perform(patch("/api/rides/ride-1/complete")
				.header(HttpHeaders.AUTHORIZATION, bearer("DRIVER", "A001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"actualDistance\":8.5}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("COMPLETED"));
	}

	@Test
	void passengerCompleteReturnsForbidden() throws Exception {
		mockMvc.perform(patch("/api/rides/ride-1/complete")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"actualDistance\":8.5}"))
			.andExpect(status().isForbidden());
	}

	@Test
	void passengerCancelsOwnRideReturnsSuccess() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		mockMvc.perform(patch("/api/rides/ride-1/cancel")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(cancelJson()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"));
	}

	@Test
	void passengerCancellingAnotherPassengerRideReturnsForbidden() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P999", null, RideStatus.REQUESTED)));

		mockMvc.perform(patch("/api/rides/ride-1/cancel")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(cancelJson()))
			.andExpect(status().isForbidden());
	}

	@Test
	void adminCancelsRideReturnsSuccess() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P999", null, RideStatus.REQUESTED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		mockMvc.perform(patch("/api/rides/ride-1/cancel")
				.header(HttpHeaders.AUTHORIZATION, bearer("ADMIN", "A001"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(cancelJson()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"));
	}

	@Test
	void authenticatedGetReturnsSuccess() throws Exception {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));

		mockMvc.perform(get("/api/rides/ride-1")
				.header(HttpHeaders.AUTHORIZATION, bearer("PASSENGER", "P001")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value("ride-1"));
	}

	@Test
	void unauthenticatedGetReturnsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/rides/ride-1"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void swaggerOpenApiRemainsPublic() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk());
	}

	private static String bearer(String role, String accountId) throws Exception {
		return "Bearer " + jwt(role, accountId);
	}

	private static String jwt(String role, String accountId) throws Exception {
		byte[] secret = TEST_SECRET.getBytes(StandardCharsets.UTF_8);
		SignedJWT signedJwt = new SignedJWT(
			new JWSHeader(JWSAlgorithm.HS256),
			new JWTClaimsSet.Builder()
				.subject((accountId == null ? "missing" : accountId.toLowerCase()) + "@example.test")
				.claim("accountId", accountId)
				.claim("role", role)
				.expirationTime(Date.from(Instant.now().plusSeconds(300)))
				.build()
		);
		signedJwt.sign(new MACSigner(new SecretKeySpec(secret, "HmacSHA256")));
		return signedJwt.serialize();
	}

	private static String createRideJson(String passengerId) {
		return """
			{
			  "passengerId": "%s",
			  "pickup": {
			    "placeName": "Colombo Fort",
			    "latitude": 6.9344,
			    "longitude": 79.8428
			  },
			  "destination": {
			    "placeName": "Bambalapitiya",
			    "latitude": 6.8936,
			    "longitude": 79.8563
			  }
			}
			""".formatted(passengerId);
	}

	private static String cancelJson() {
		return "{\"reason\":\"Passenger changed plans\"}";
	}

	private static Ride sampleRide(String id, String passengerId, String driverId, RideStatus status) {
		Ride ride = Ride.requested(
			passengerId,
			new RideLocation("Colombo Fort", 6.9344, 79.8428),
			new RideLocation("Bambalapitiya", 6.8936, 79.8563)
		);
		ride.setId(id);
		ride.setDriverId(driverId);
		ride.setStatus(status);
		ride.setCreatedAt(Instant.parse("2026-09-25T04:00:00Z"));
		ride.setUpdatedAt(Instant.parse("2026-09-25T04:00:00Z"));
		return ride;
	}
}

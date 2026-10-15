package com.ridelink.ride_management_service.client;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Synchronous REST client for the Driver &amp; Vehicle Service (Member 2).
 *
 * Used when a ride is assigned (workflow 4): before a driverId is stored on
 * the ride, the Ride Management Service verifies through the driver's PUBLIC
 * API that the driver exists and is currently ONLINE. Stable identifiers and
 * public APIs are used - no cross-service database access.
 *
 * Communication choice: synchronous REST (JSON over HTTP).
 * Justification: the eligibility verdict is required BEFORE the assignment
 * response can be produced, so an immediate request/response fits the
 * context; an asynchronous queue would only add latency and infrastructure
 * for a single read of an existing resource.
 *
 * Expected contract (verified against DriverController):
 * <pre>
 * GET {base-url}/api/drivers/{driverId}
 * 200 -&gt; { "id": "...", "availabilityStatus": "ONLINE" | "OFFLINE", ... }
 * 404 -&gt; driver does not exist
 * </pre>
 *
 * Failure behaviour: an unreachable driver service (or an unusable payload)
 * is logged and reported as {@link DriverLookup#UNKNOWN} - the caller then
 * FAILS OPEN and assigns without the verdict, so a driver-service outage
 * never blocks ride assignment (same philosophy as the fare service's ride
 * lookup). A definitive "driver does not exist" (404) and an explicit
 * OFFLINE verdict are NOT fail-open: they are returned verbatim so the
 * service can reject the assignment with a clear error instead of a fake
 * assignment.
 *
 * Authentication: driver-vehicle-service requires a JWT on every request, so
 * the inbound caller's {@code Authorization: Bearer} header is forwarded on
 * this outbound call (token propagation - the service never calls another
 * service anonymously).
 */
@Component
public class DriverVehicleClient {

	private static final Logger log = LoggerFactory.getLogger(DriverVehicleClient.class);

	/** Verdict of the driver eligibility lookup. */
	public enum DriverLookup {
		/** Driver exists and is ONLINE - eligible for assignment. */
		ONLINE,
		/** Driver exists but is OFFLINE - assignment must be rejected. */
		OFFLINE,
		/** Driver-vehicle-service answered 404 - the driverId is unknown. */
		NOT_FOUND,
		/** Verdict could not be obtained (service unreachable, bad payload). */
		UNKNOWN
	}

	private final RestClient restClient;
	private final String baseUrl;

	public DriverVehicleClient(@Value("${driver-service.base-url}") String baseUrl) {
		this.baseUrl = baseUrl;
		this.restClient = RestClient.builder().baseUrl(baseUrl).build();
	}

	/**
	 * Verifies a driver's existence and availability through the Driver &amp;
	 * Vehicle Service.
	 *
	 * @param driverId the candidate driver's stable identifier
	 * @return the lookup verdict; never throws - failures degrade to
	 *         {@link DriverLookup#UNKNOWN} so the caller can fail open
	 */
	public DriverLookup lookupAvailability(String driverId) {
		if (driverId == null || driverId.isBlank()) {
			return DriverLookup.UNKNOWN;
		}
		try {
			DriverResponse driver = restClient.get()
				.uri("/api/drivers/{driverId}", driverId)
				.headers(headers -> currentBearerToken()
					.ifPresent(token -> headers.set(HttpHeaders.AUTHORIZATION, token)))
				.retrieve()
				.body(DriverResponse.class);
			if (driver == null || driver.availabilityStatus() == null) {
				log.warn("driver-vehicle-service returned no usable availabilityStatus for driver {}", driverId);
				return DriverLookup.UNKNOWN;
			}
			DriverLookup verdict = "OFFLINE".equals(driver.availabilityStatus())
				? DriverLookup.OFFLINE
				: DriverLookup.ONLINE;
			log.info("Driver {} eligibility from driver-vehicle-service at {}: {}",
				driverId, baseUrl, verdict);
			return verdict;
		} catch (HttpClientErrorException.NotFound exception) {
			log.warn("Driver {} does not exist in driver-vehicle-service", driverId);
			return DriverLookup.NOT_FOUND;
		} catch (RestClientException exception) {
			log.warn("Could not verify driver {} with driver-vehicle-service at {} - failing open: {}",
				driverId, baseUrl, exception.getMessage());
			return DriverLookup.UNKNOWN;
		}
	}

	/**
	 * Returns the inbound {@code Authorization: Bearer <JWT>} header so it can
	 * be forwarded on the outbound call (token propagation).
	 *
	 * @return the caller's Authorization header value, or empty when there is
	 *         no servlet request in scope (unit tests, background jobs)
	 */
	private static Optional<String> currentBearerToken() {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		if (attributes instanceof ServletRequestAttributes servletAttributes) {
			String authorization = servletAttributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
			if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
				return Optional.of(authorization);
			}
		}
		return Optional.empty();
	}

	/** Minimal projection of the driver-vehicle-service /api/drivers/{id} response. */
	private record DriverResponse(String id, String availabilityStatus) {
	}
}

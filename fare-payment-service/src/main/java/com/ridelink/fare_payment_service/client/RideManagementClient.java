package com.ridelink.fare_payment_service.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

/**
 * Synchronous REST client for the Ride Management Service (Member 3).
 *
 * Used when a fare is finalized: a completed ride knows its ACTUAL travelled
 * distance, which is the authoritative input for the final fare calculation
 * (workflow 5 -&gt; 6 boundary). The fare is recalculated from that value.
 *
 * Communication choice: synchronous REST (JSON over HTTP).
 * Justification: the final distance is required BEFORE the finalize response
 * can be produced, so an immediate request/response fits the context; an
 * asynchronous queue would only add latency and infrastructure for a single
 * read of an existing resource.
 *
 * Expected contract (verified against FareRideCompatibilityController):
 * <pre>
 * GET {base-url}/rides/{rideId}
 * 200 -&gt; { "rideId": "...", "status": "COMPLETED", "distanceKm": 7.7 }
 * 404 -&gt; ride does not exist
 * </pre>
 *
 * Failure behaviour: every failure (service unreachable, ride unknown,
 * unusable payload) is logged and swallowed - the caller falls back to the
 * estimated distance, so a ride-management outage never blocks finalization.
 * No cross-service database access: the data is obtained through the public API.
 *
 * Authentication: ride-management requires a JWT on every request, so the
 * inbound caller's {@code Authorization: Bearer} header is forwarded on this
 * outbound call (token propagation - the service never calls another service
 * anonymously).
 */
@Component
public class RideManagementClient {

	private static final Logger log = LoggerFactory.getLogger(RideManagementClient.class);

	private final RestClient restClient;
	private final String baseUrl;

	public RideManagementClient(@Value("${ride-management.base-url}") String baseUrl) {
		this.baseUrl = baseUrl;
		this.restClient = RestClient.builder().baseUrl(baseUrl).build();
	}

	/**
	 * Returns the inbound {@code Authorization: Bearer <JWT>} header so it can
	 * be forwarded on the outbound call (token propagation).
	 *
	 * @return the caller's Authorization header value, or empty when there is
	 *         no servlet request in scope (unit tests, background jobs) - the
	 *         call then simply follows the documented fail-open path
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

	/**
	 * Fetches the actual distance of a completed ride.
	 *
	 * @return the distance in km, or empty when it could not be obtained
	 *         (service down, ride unknown, unusable data)
	 */
	public Optional<Double> fetchActualDistanceKm(String rideId) {
		if (rideId == null || rideId.isBlank()) {
			return Optional.empty();
		}
		try {
			RideResponse ride = restClient.get()
				.uri("/rides/{rideId}", rideId)
				.headers(headers -> currentBearerToken()
					.ifPresent(token -> headers.set(HttpHeaders.AUTHORIZATION, token)))
				.retrieve()
				.body(RideResponse.class);
			if (ride == null || ride.distanceKm() == null || ride.distanceKm() <= 0) {
				log.warn("ride-management returned no usable distanceKm for ride {}", rideId);
				return Optional.empty();
			}
			log.info("Fetched ride {} from ride-management: status={}, distanceKm={} km",
				rideId, ride.status(), ride.distanceKm());
			return Optional.of(ride.distanceKm());
		} catch (RestClientException e) {
			log.warn("Could not fetch ride {} from ride-management at {} - falling back to estimated distance: {}",
				rideId, baseUrl, e.getMessage());
			return Optional.empty();
		}
	}

	/** Minimal projection of the ride-management /rides/{id} response. */
	public record RideResponse(String id, String rideId, String status, Double distanceKm) {
	}
}

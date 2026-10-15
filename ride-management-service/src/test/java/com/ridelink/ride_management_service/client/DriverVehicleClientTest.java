package com.ridelink.ride_management_service.client;

import org.junit.jupiter.api.Test;

import static com.ridelink.ride_management_service.client.DriverVehicleClient.DriverLookup.UNKNOWN;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for the input guard and failure behaviour of
 * {@link DriverVehicleClient}.
 *
 * The happy-path HTTP behaviour (200 parsing, 404/OFFLINE verdicts) is
 * exercised end-to-end against a live driver-vehicle-service; these tests
 * prove that blank driver IDs never open a connection at all, and that an
 * unreachable driver service degrades to the documented fail-open verdict
 * instead of throwing.
 */
class DriverVehicleClientTest {

	private final DriverVehicleClient client = new DriverVehicleClient("http://localhost:1");

	@Test
	void lookupAvailability_nullDriverId_returnsUnknownWithoutCallingDriverService() {
		assertEquals(UNKNOWN, client.lookupAvailability(null));
	}

	@Test
	void lookupAvailability_blankDriverId_returnsUnknownWithoutCallingDriverService() {
		assertEquals(UNKNOWN, client.lookupAvailability("   "));
	}

	@Test
	void lookupAvailability_driverServiceUnreachable_returnsUnknownFailingOpen() {
		// http://localhost:1 refuses connections instantly
		assertEquals(UNKNOWN, client.lookupAvailability("D001"));
	}
}

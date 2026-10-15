package com.ridelink.ride_management_service.exception;

/**
 * Thrown when a ride assignment targets a driverId that the Driver &amp;
 * Vehicle Service does not know (HTTP 404, error code DRIVER_NOT_FOUND).
 */
public class DriverNotFoundException extends RuntimeException {

	public DriverNotFoundException(String driverId) {
		super("Driver " + driverId + " does not exist in Driver & Vehicle Service");
	}
}

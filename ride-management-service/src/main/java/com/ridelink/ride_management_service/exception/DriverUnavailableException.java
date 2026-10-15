package com.ridelink.ride_management_service.exception;

/**
 * Thrown when a ride assignment targets a driver that exists but is not
 * currently available (OFFLINE) - HTTP 409, error code DRIVER_NOT_AVAILABLE.
 */
public class DriverUnavailableException extends RuntimeException {

	public DriverUnavailableException(String message) {
		super(message);
	}
}

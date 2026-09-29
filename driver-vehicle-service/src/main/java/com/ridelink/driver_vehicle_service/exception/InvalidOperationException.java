package com.ridelink.driver_vehicle_service.exception;

/** Thrown when a request is well-formed but violates a business rule. */
public class InvalidOperationException extends RuntimeException {
    public InvalidOperationException(String message) {
        super(message);
    }
}

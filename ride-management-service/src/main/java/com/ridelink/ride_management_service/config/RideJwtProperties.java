package com.ridelink.ride_management_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ridelink.jwt")
public record RideJwtProperties(String secret) {
}

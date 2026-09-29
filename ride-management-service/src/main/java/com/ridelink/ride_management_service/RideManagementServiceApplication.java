package com.ridelink.ride_management_service;

import com.ridelink.ride_management_service.config.RideJwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(RideJwtProperties.class)
public class RideManagementServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(RideManagementServiceApplication.class, args);
	}

}

package com.ridelink.ride_management_service.service;

import java.util.List;
import java.util.Objects;

import com.ridelink.ride_management_service.client.DriverVehicleClient;
import com.ridelink.ride_management_service.client.DriverVehicleClient.DriverLookup;
import com.ridelink.ride_management_service.dto.AssignDriverRequest;
import com.ridelink.ride_management_service.dto.CancelRideRequest;
import com.ridelink.ride_management_service.dto.CompleteRideRequest;
import com.ridelink.ride_management_service.dto.CreateRideRequest;
import com.ridelink.ride_management_service.dto.FareRideResponse;
import com.ridelink.ride_management_service.dto.RideMapper;
import com.ridelink.ride_management_service.dto.RideResponse;
import com.ridelink.ride_management_service.entity.Ride;
import com.ridelink.ride_management_service.entity.RideStatus;
import com.ridelink.ride_management_service.exception.DriverNotFoundException;
import com.ridelink.ride_management_service.exception.DriverUnavailableException;
import com.ridelink.ride_management_service.exception.InvalidRideStateException;
import com.ridelink.ride_management_service.exception.RideNotFoundException;
import com.ridelink.ride_management_service.repository.RideRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RideService {

	private static final Logger log = LoggerFactory.getLogger(RideService.class);

	private final RideRepository rideRepository;
	private final DriverVehicleClient driverVehicleClient;

	public RideService(RideRepository rideRepository, DriverVehicleClient driverVehicleClient) {
		this.rideRepository = rideRepository;
		this.driverVehicleClient = driverVehicleClient;
	}

	public RideResponse createRide(CreateRideRequest request) {
		// Temporary integration assumption: passenger IDs are trusted until Account Service contracts are finalized.
		Ride ride = Ride.requested(
			request.passengerId(),
			RideMapper.toLocation(request.pickup()),
			RideMapper.toLocation(request.destination())
		);
		Ride savedRide = rideRepository.save(ride);
		return RideMapper.toResponse(savedRide);
	}

	public RideResponse getRideById(String rideId) {
		return rideRepository.findById(rideId)
			.map(RideMapper::toResponse)
			.orElseThrow(() -> new RideNotFoundException(rideId));
	}

	public FareRideResponse getFareRideById(String rideId) {
		return RideMapper.toFareResponse(findRideOrThrow(rideId));
	}

	public List<RideResponse> getRides(String passengerId, String driverId, RideStatus status) {
		List<Ride> rides = findRides(passengerId, driverId, status);
		return rides.stream()
			.map(RideMapper::toResponse)
			.toList();
	}

	public RideResponse assignDriver(String rideId, AssignDriverRequest request) {
		if (!hasText(request.driverId())) {
			throw new IllegalArgumentException("driverId is required");
		}
		Ride ride = findRideOrThrow(rideId);
		enforceDriverEligibility(request.driverId());
		transitionRide(ride, RideStatus.ASSIGNED);
		ride.setDriverId(request.driverId());
		return saveAndMap(ride);
	}

	/**
	 * Inter-service interaction (workflow 4): the Ride Management Service asks
	 * the Driver &amp; Vehicle Service whether the candidate driver exists and
	 * is ONLINE before the assignment is accepted.
	 *
	 * <ul>
	 * <li>ONLINE - eligible, assignment proceeds.</li>
	 * <li>OFFLINE - rejected with HTTP 409 (DRIVER_NOT_AVAILABLE): a clear
	 *     error instead of a fake assignment.</li>
	 * <li>NOT_FOUND - rejected with HTTP 404 (DRIVER_NOT_FOUND).</li>
	 * <li>UNKNOWN (driver service unreachable) - the assignment FAILS OPEN and
	 *     proceeds, so a driver-service outage never blocks ride assignment;
	 *     the fallback is logged.</li>
	 * </ul>
	 */
	private void enforceDriverEligibility(String driverId) {
		DriverLookup verdict = driverVehicleClient.lookupAvailability(driverId);
		switch (verdict) {
			case OFFLINE -> throw new DriverUnavailableException(
				"Driver " + driverId + " is OFFLINE and cannot be assigned");
			case NOT_FOUND -> throw new DriverNotFoundException(driverId);
			case UNKNOWN -> log.warn(
				"Driver {} could not be verified with driver-vehicle-service - assignment proceeds (fail-open)",
				driverId);
			case ONLINE -> { /* eligible - proceed */ }
		}
	}

	public RideResponse acceptRide(String rideId) {
		Ride ride = findRideOrThrow(rideId);
		if (!hasText(ride.getDriverId())) {
			throw new InvalidRideStateException("Ride must have an assigned driver before it can be accepted");
		}
		transitionRide(ride, RideStatus.ACCEPTED);
		return saveAndMap(ride);
	}

	public RideResponse startRide(String rideId) {
		Ride ride = findRideOrThrow(rideId);
		transitionRide(ride, RideStatus.IN_PROGRESS);
		return saveAndMap(ride);
	}

	public RideResponse completeRide(String rideId, CompleteRideRequest request) {
		if (request.actualDistance() == null || request.actualDistance() <= 0) {
			throw new IllegalArgumentException("actualDistance must be greater than 0");
		}
		Ride ride = findRideOrThrow(rideId);
		transitionRide(ride, RideStatus.COMPLETED);
		ride.setActualDistance(request.actualDistance());
		return saveAndMap(ride);
	}

	public RideResponse cancelRide(String rideId, CancelRideRequest request) {
		if (!hasText(request.reason())) {
			throw new IllegalArgumentException("cancellation reason is required");
		}
		Ride ride = findRideOrThrow(rideId);
		transitionRide(ride, RideStatus.CANCELLED, request.reason());
		return saveAndMap(ride);
	}

	private List<Ride> findRides(String passengerId, String driverId, RideStatus status) {
		int filterCount = 0;
		filterCount += hasText(passengerId) ? 1 : 0;
		filterCount += hasText(driverId) ? 1 : 0;
		filterCount += status != null ? 1 : 0;

		if (filterCount == 0) {
			return rideRepository.findAll();
		}
		if (filterCount == 1) {
			if (hasText(passengerId)) {
				return rideRepository.findByPassengerId(passengerId);
			}
			if (hasText(driverId)) {
				return rideRepository.findByDriverId(driverId);
			}
			return rideRepository.findByStatus(status);
		}

		return rideRepository.findAll()
			.stream()
			.filter(ride -> !hasText(passengerId) || Objects.equals(ride.getPassengerId(), passengerId))
			.filter(ride -> !hasText(driverId) || Objects.equals(ride.getDriverId(), driverId))
			.filter(ride -> status == null || ride.getStatus() == status)
			.toList();
	}

	private Ride findRideOrThrow(String rideId) {
		return rideRepository.findById(rideId)
			.orElseThrow(() -> new RideNotFoundException(rideId));
	}

	private RideResponse saveAndMap(Ride ride) {
		return RideMapper.toResponse(rideRepository.save(ride));
	}

	private void transitionRide(Ride ride, RideStatus nextStatus) {
		transitionRide(ride, nextStatus, null);
	}

	private void transitionRide(Ride ride, RideStatus nextStatus, String cancellationReason) {
		try {
			ride.transitionTo(nextStatus, cancellationReason);
		} catch (IllegalStateException exception) {
			throw new InvalidRideStateException(exception.getMessage());
		}
	}

	private boolean hasText(String value) {
		return value != null && !value.isBlank();
	}
}

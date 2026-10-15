package com.ridelink.ride_management_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.ridelink.ride_management_service.client.DriverVehicleClient;
import com.ridelink.ride_management_service.client.DriverVehicleClient.DriverLookup;
import com.ridelink.ride_management_service.dto.AssignDriverRequest;
import com.ridelink.ride_management_service.dto.CancelRideRequest;
import com.ridelink.ride_management_service.dto.CompleteRideRequest;
import com.ridelink.ride_management_service.dto.CreateRideRequest;
import com.ridelink.ride_management_service.dto.FareRideResponse;
import com.ridelink.ride_management_service.dto.LocationRequest;
import com.ridelink.ride_management_service.dto.RideResponse;
import com.ridelink.ride_management_service.entity.Ride;
import com.ridelink.ride_management_service.entity.RideLocation;
import com.ridelink.ride_management_service.entity.RideStatus;
import com.ridelink.ride_management_service.exception.DriverNotFoundException;
import com.ridelink.ride_management_service.exception.DriverUnavailableException;
import com.ridelink.ride_management_service.exception.InvalidRideStateException;
import com.ridelink.ride_management_service.exception.RideNotFoundException;
import com.ridelink.ride_management_service.repository.RideRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RideServiceTest {

	private RideRepository rideRepository;

	private DriverVehicleClient driverVehicleClient;

	private RideService rideService;

	@BeforeEach
	void setUp() {
		rideRepository = mock(RideRepository.class);
		driverVehicleClient = mock(DriverVehicleClient.class);
		// happy-path default: the driver service confirms the driver is ONLINE
		when(driverVehicleClient.lookupAvailability(any())).thenReturn(DriverLookup.ONLINE);
		rideService = new RideService(rideRepository, driverVehicleClient);
	}

	@Test
	void createsRideAsRequestedWithoutDriverAndMapsLocations() {
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> {
			Ride ride = invocation.getArgument(0);
			ride.setId("ride-1");
			ride.setCreatedAt(Instant.parse("2026-09-25T04:00:00Z"));
			ride.setUpdatedAt(Instant.parse("2026-09-25T04:00:00Z"));
			return ride;
		});

		RideResponse response = rideService.createRide(createRequest());

		assertThat(response.id()).isEqualTo("ride-1");
		assertThat(response.passengerId()).isEqualTo("P001");
		assertThat(response.status()).isEqualTo(RideStatus.REQUESTED);
		assertThat(response.driverId()).isNull();
		assertThat(response.pickup().placeName()).isEqualTo("Colombo Fort");
		assertThat(response.pickup().latitude()).isEqualTo(6.9344);
		assertThat(response.destination().placeName()).isEqualTo("Bambalapitiya");
		assertThat(response.destination().longitude()).isEqualTo(79.8563);
		assertThat(response.requestedAt()).isNotNull();

		ArgumentCaptor<Ride> captor = ArgumentCaptor.forClass(Ride.class);
		verify(rideRepository).save(captor.capture());
		Ride savedRide = captor.getValue();
		assertThat(savedRide.getStatus()).isEqualTo(RideStatus.REQUESTED);
		assertThat(savedRide.getDriverId()).isNull();
		assertThat(savedRide.getPickup().getPlaceName()).isEqualTo("Colombo Fort");
		assertThat(savedRide.getDestination().getPlaceName()).isEqualTo("Bambalapitiya");
	}

	@Test
	void retrievesExistingRideById() {
		Ride ride = sampleRide("ride-1", "P001", null, RideStatus.REQUESTED);
		when(rideRepository.findById("ride-1")).thenReturn(Optional.of(ride));

		RideResponse response = rideService.getRideById("ride-1");

		assertThat(response.id()).isEqualTo("ride-1");
		assertThat(response.passengerId()).isEqualTo("P001");
	}

	@Test
	void retrievesFareRideProjectionById() {
		Ride ride = sampleRide("ride-1", "P001", "D001", RideStatus.COMPLETED);
		ride.setActualDistance(8.5);
		when(rideRepository.findById("ride-1")).thenReturn(Optional.of(ride));

		FareRideResponse response = rideService.getFareRideById("ride-1");

		assertThat(response.rideId()).isEqualTo("ride-1");
		assertThat(response.status()).isEqualTo(RideStatus.COMPLETED);
		assertThat(response.distanceKm()).isEqualTo(8.5);
	}

	@Test
	void missingFareRideProjectionThrowsException() {
		when(rideRepository.findById("missing")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> rideService.getFareRideById("missing"))
			.isInstanceOf(RideNotFoundException.class)
			.hasMessageContaining("missing");
	}

	@Test
	void missingRideByIdThrowsException() {
		when(rideRepository.findById("missing")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> rideService.getRideById("missing"))
			.isInstanceOf(RideNotFoundException.class)
			.hasMessageContaining("missing");
	}

	@Test
	void retrievesRidesByPassengerId() {
		when(rideRepository.findByPassengerId("P001"))
			.thenReturn(List.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));

		List<RideResponse> responses = rideService.getRides("P001", null, null);

		assertThat(responses).hasSize(1);
		assertThat(responses.get(0).passengerId()).isEqualTo("P001");
		verify(rideRepository).findByPassengerId("P001");
	}

	@Test
	void retrievesRidesByDriverId() {
		when(rideRepository.findByDriverId("D001"))
			.thenReturn(List.of(sampleRide("ride-2", "P002", "D001", RideStatus.ASSIGNED)));

		List<RideResponse> responses = rideService.getRides(null, "D001", null);

		assertThat(responses).hasSize(1);
		assertThat(responses.get(0).driverId()).isEqualTo("D001");
		verify(rideRepository).findByDriverId("D001");
	}

	@Test
	void retrievesRidesByStatus() {
		when(rideRepository.findByStatus(RideStatus.REQUESTED))
			.thenReturn(List.of(sampleRide("ride-3", "P003", null, RideStatus.REQUESTED)));

		List<RideResponse> responses = rideService.getRides(null, null, RideStatus.REQUESTED);

		assertThat(responses).hasSize(1);
		assertThat(responses.get(0).status()).isEqualTo(RideStatus.REQUESTED);
		verify(rideRepository).findByStatus(RideStatus.REQUESTED);
	}

	@Test
	void assignsDriverToRequestedRide() {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RideResponse response = rideService.assignDriver("ride-1", new AssignDriverRequest("D001"));

		assertThat(response.status()).isEqualTo(RideStatus.ASSIGNED);
		assertThat(response.driverId()).isEqualTo("D001");
		assertThat(response.assignedAt()).isNotNull();
		assertThat(response.updatedAt()).isNotNull();
		Ride savedRide = capturedSavedRide();
		assertThat(savedRide.getDriverId()).isEqualTo("D001");
		assertThat(savedRide.getAssignedAt()).isNotNull();
		// inter-service interaction: the driver service was consulted first
		verify(driverVehicleClient).lookupAvailability("D001");
	}

	@Test
	void rejectsAssignmentWhenDriverIsOffline() {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));
		when(driverVehicleClient.lookupAvailability("D001")).thenReturn(DriverLookup.OFFLINE);

		assertThatThrownBy(() -> rideService.assignDriver("ride-1", new AssignDriverRequest("D001")))
			.isInstanceOf(DriverUnavailableException.class)
			.hasMessageContaining("OFFLINE");
		verify(rideRepository, never()).save(any(Ride.class));
	}

	@Test
	void rejectsAssignmentWhenDriverDoesNotExist() {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));
		when(driverVehicleClient.lookupAvailability("D999")).thenReturn(DriverLookup.NOT_FOUND);

		assertThatThrownBy(() -> rideService.assignDriver("ride-1", new AssignDriverRequest("D999")))
			.isInstanceOf(DriverNotFoundException.class)
			.hasMessageContaining("D999");
		verify(rideRepository, never()).save(any(Ride.class));
	}

	@Test
	void assignsDriverWhenDriverServiceIsUnreachable() {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", null, RideStatus.REQUESTED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(driverVehicleClient.lookupAvailability("D001")).thenReturn(DriverLookup.UNKNOWN);

		RideResponse response = rideService.assignDriver("ride-1", new AssignDriverRequest("D001"));

		assertThat(response.status()).isEqualTo(RideStatus.ASSIGNED);
		assertThat(response.driverId()).isEqualTo("D001");
	}

	@Test
	void doesNotQueryDriverServiceWhenDriverIdIsBlank() {
		assertThatThrownBy(() -> rideService.assignDriver("ride-1", new AssignDriverRequest(" ")))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("driverId");
		verifyNoInteractions(driverVehicleClient);
	}

	@Test
	void acceptsAssignedRide() {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", "D001", RideStatus.ASSIGNED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RideResponse response = rideService.acceptRide("ride-1");

		assertThat(response.status()).isEqualTo(RideStatus.ACCEPTED);
		assertThat(response.acceptedAt()).isNotNull();
		assertThat(response.updatedAt()).isNotNull();
	}

	@Test
	void startsAcceptedRide() {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", "D001", RideStatus.ACCEPTED)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RideResponse response = rideService.startRide("ride-1");

		assertThat(response.status()).isEqualTo(RideStatus.IN_PROGRESS);
		assertThat(response.startedAt()).isNotNull();
		assertThat(response.updatedAt()).isNotNull();
	}

	@Test
	void completesInProgressRideAndStoresActualDistance() {
		when(rideRepository.findById("ride-1"))
			.thenReturn(Optional.of(sampleRide("ride-1", "P001", "D001", RideStatus.IN_PROGRESS)));
		when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RideResponse response = rideService.completeRide("ride-1", new CompleteRideRequest(8.5));

		assertThat(response.status()).isEqualTo(RideStatus.COMPLETED);
		assertThat(response.actualDistance()).isEqualTo(8.5);
		assertThat(response.completedAt()).isNotNull();
		assertThat(response.updatedAt()).isNotNull();
	}

	@Test
	void cancelsRequestedAssignedAndAcceptedRides() {
		for (RideStatus status : List.of(RideStatus.REQUESTED, RideStatus.ASSIGNED, RideStatus.ACCEPTED)) {
			Ride ride = sampleRide("ride-" + status, "P001", status == RideStatus.REQUESTED ? null : "D001", status);
			when(rideRepository.findById(ride.getId())).thenReturn(Optional.of(ride));
			when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

			RideResponse response = rideService.cancelRide(ride.getId(), new CancelRideRequest("Passenger changed plans"));

			assertThat(response.status()).isEqualTo(RideStatus.CANCELLED);
			assertThat(response.cancellationReason()).isEqualTo("Passenger changed plans");
			assertThat(response.cancelledAt()).isNotNull();
			assertThat(response.updatedAt()).isNotNull();
		}
	}

	@Test
	void rejectsInvalidLifecycleOperations() {
		assertInvalidTransition(RideStatus.REQUESTED, () -> rideService.acceptRide("ride-1"));
		assertInvalidTransition(RideStatus.REQUESTED, () -> rideService.startRide("ride-1"));
		assertInvalidTransition(RideStatus.ASSIGNED, () -> rideService.completeRide("ride-1", new CompleteRideRequest(8.5)));
		assertInvalidTransition(RideStatus.ACCEPTED, () -> rideService.completeRide("ride-1", new CompleteRideRequest(8.5)));
		assertInvalidTransition(RideStatus.IN_PROGRESS, () -> rideService.cancelRide("ride-1", new CancelRideRequest("Too late")));
		assertInvalidTransition(RideStatus.COMPLETED, () -> rideService.cancelRide("ride-1", new CancelRideRequest("Too late")));
		assertInvalidTransition(RideStatus.CANCELLED, () -> rideService.startRide("ride-1"));
		assertInvalidTransition(RideStatus.ASSIGNED, () -> rideService.assignDriver("ride-1", new AssignDriverRequest("D001")));
	}

	@Test
	void actionOnMissingRideThrowsException() {
		when(rideRepository.findById("missing")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> rideService.startRide("missing"))
			.isInstanceOf(RideNotFoundException.class)
			.hasMessageContaining("missing");
	}

	@Test
	void rejectsBlankDriverIdBeforeAssignment() {
		assertThatThrownBy(() -> rideService.assignDriver("ride-1", new AssignDriverRequest(" ")))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("driverId");
		verifyNoMoreInteractions(rideRepository);
	}

	@Test
	void rejectsInvalidActualDistanceBeforeCompletion() {
		assertThatThrownBy(() -> rideService.completeRide("ride-1", new CompleteRideRequest(0.0)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("actualDistance");
		verifyNoMoreInteractions(rideRepository);
	}

	@Test
	void rejectsBlankCancellationReasonBeforeCancellation() {
		assertThatThrownBy(() -> rideService.cancelRide("ride-1", new CancelRideRequest(" ")))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("reason");
		verifyNoMoreInteractions(rideRepository);
	}

	private static CreateRideRequest createRequest() {
		return new CreateRideRequest(
			"P001",
			new LocationRequest("Colombo Fort", 6.9344, 79.8428),
			new LocationRequest("Bambalapitiya", 6.8936, 79.8563)
		);
	}

	private Ride capturedSavedRide() {
		ArgumentCaptor<Ride> captor = ArgumentCaptor.forClass(Ride.class);
		verify(rideRepository).save(captor.capture());
		return captor.getValue();
	}

	private void assertInvalidTransition(RideStatus currentStatus, Runnable action) {
		Ride ride = sampleRide("ride-1", "P001", currentStatus == RideStatus.REQUESTED ? null : "D001", currentStatus);
		when(rideRepository.findById("ride-1")).thenReturn(Optional.of(ride));

		assertThatThrownBy(action::run)
			.isInstanceOf(InvalidRideStateException.class);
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

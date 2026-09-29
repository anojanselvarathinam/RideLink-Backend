package com.ridelink.driver_vehicle_service.service;

import com.ridelink.driver_vehicle_service.dto.DriverRequest;
import com.ridelink.driver_vehicle_service.dto.DriverResponse;
import com.ridelink.driver_vehicle_service.dto.LocationUpdateRequest;
import com.ridelink.driver_vehicle_service.entity.AvailabilityStatus;
import com.ridelink.driver_vehicle_service.entity.Driver;
import com.ridelink.driver_vehicle_service.exception.DuplicateResourceException;
import com.ridelink.driver_vehicle_service.exception.InvalidOperationException;
import com.ridelink.driver_vehicle_service.exception.ResourceNotFoundException;
import com.ridelink.driver_vehicle_service.repository.DriverRepository;
import com.ridelink.driver_vehicle_service.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DriverServiceImpl implements DriverService {

    private final DriverRepository driverRepository;

    @Override
    public DriverResponse createDriver(DriverRequest request) {
        String vehicleNumber = request.getVehicleNumber().trim().toUpperCase();

        if (driverRepository.existsByUserId(request.getUserId())) {
            throw new DuplicateResourceException("A driver profile already exists for user id: " + request.getUserId());
        }
        if (driverRepository.existsByVehicleNumber(vehicleNumber)) {
            throw new DuplicateResourceException("Vehicle number already registered: " + vehicleNumber);
        }

        Driver driver = new Driver();
        driver.setUserId(request.getUserId());
        driver.setVehicleNumber(vehicleNumber);
        driver.setVehicleType(request.getVehicleType());
        driver.setServiceArea(request.getServiceArea().trim());
        driver.setAvailabilityStatus(AvailabilityStatus.OFFLINE);

        return mapToResponse(driverRepository.save(driver));
    }

    @Override
    public DriverResponse getDriverById(String id) {
        return mapToResponse(findDriver(id));
    }

    @Override
    public List<DriverResponse> getAllDrivers() {
        return driverRepository.findAll().stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public DriverResponse updateAvailability(String id, AvailabilityStatus status) {
        Driver driver = findDriver(id);

        if (status == AvailabilityStatus.ONLINE
                && (driver.getCurrentLat() == null || driver.getCurrentLng() == null)) {
            throw new InvalidOperationException("Driver must have a current location before going ONLINE");
        }

        driver.setAvailabilityStatus(status);
        return mapToResponse(driverRepository.save(driver));
    }

    @Override
    public DriverResponse updateLocation(String id, LocationUpdateRequest request) {
        Driver driver = findDriver(id);
        driver.setCurrentLat(request.getCurrentLat());
        driver.setCurrentLng(request.getCurrentLng());
        return mapToResponse(driverRepository.save(driver));
    }

    @Override
    public List<DriverResponse> getAvailableDrivers(String serviceArea, Double pickupLat, Double pickupLng) {
        if (serviceArea == null || serviceArea.isBlank()) {
            throw new IllegalArgumentException("Service area is required");
        }
        if ((pickupLat == null) != (pickupLng == null)) {
            throw new IllegalArgumentException("Both pickupLat and pickupLng must be provided together");
        }

        List<Driver> eligible = driverRepository.findByServiceAreaIgnoreCaseAndAvailabilityStatus(
                serviceArea.trim(), AvailabilityStatus.ONLINE);

        if (pickupLat != null) {
            return eligible.stream()
                    .sorted(Comparator.comparingDouble(d -> distanceToPickup(d, pickupLat, pickupLng)))
                    .map(this::mapToResponse)
                    .toList();
        }
        return eligible.stream().map(this::mapToResponse).toList();
    }

    @Override
    public void deleteDriver(String id) {
        Driver driver = findDriver(id);
        if (driver.getAvailabilityStatus() == AvailabilityStatus.ON_RIDE) {
            throw new InvalidOperationException("Cannot delete a driver who is currently on a ride");
        }
        driverRepository.deleteById(id);
    }

    private Driver findDriver(String id) {
        return driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found with id: " + id));
    }

    private double distanceToPickup(Driver driver, double pickupLat, double pickupLng) {
        if (driver.getCurrentLat() == null || driver.getCurrentLng() == null) {
            return Double.MAX_VALUE;
        }
        return GeoUtils.distanceKm(pickupLat, pickupLng, driver.getCurrentLat(), driver.getCurrentLng());
    }

    private DriverResponse mapToResponse(Driver driver) {
        return new DriverResponse(
                driver.getId(),
                driver.getUserId(),
                driver.getVehicleNumber(),
                driver.getVehicleType(),
                driver.getAvailabilityStatus(),
                driver.getCurrentLat(),
                driver.getCurrentLng(),
                driver.getServiceArea()
        );
    }
}

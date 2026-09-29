package com.ridelink.driver_vehicle_service.controller;

import com.ridelink.driver_vehicle_service.dto.DriverRequest;
import com.ridelink.driver_vehicle_service.dto.DriverResponse;
import com.ridelink.driver_vehicle_service.dto.LocationUpdateRequest;
import com.ridelink.driver_vehicle_service.entity.AvailabilityStatus;
import com.ridelink.driver_vehicle_service.service.DriverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/drivers")
@RequiredArgsConstructor
@Tag(name = "Drivers", description = "Driver profile, availability, location and eligible-driver lookup")
@SecurityRequirement(name = "bearerAuth")
public class DriverController {

    private final DriverService driverService;

    @PostMapping
    @Operation(summary = "Create a driver profile (DRIVER, ADMIN)")
    public ResponseEntity<DriverResponse> createDriver(@Valid @RequestBody DriverRequest request) {
        return new ResponseEntity<>(driverService.createDriver(request), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a driver by id (any authenticated user)")
    public ResponseEntity<DriverResponse> getDriverById(@PathVariable String id) {
        return ResponseEntity.ok(driverService.getDriverById(id));
    }

    @GetMapping
    @Operation(summary = "List all drivers (ADMIN)")
    public ResponseEntity<List<DriverResponse>> getAllDrivers() {
        return ResponseEntity.ok(driverService.getAllDrivers());
    }

    @PatchMapping("/{id}/availability")
    @Operation(summary = "Update availability: ONLINE, OFFLINE or ON_RIDE (DRIVER, ADMIN). "
            + "A driver must have a location before going ONLINE.")
    public ResponseEntity<DriverResponse> updateAvailability(
            @PathVariable String id,
            @RequestParam AvailabilityStatus status) {
        return ResponseEntity.ok(driverService.updateAvailability(id, status));
    }

    @PatchMapping("/{id}/location")
    @Operation(summary = "Update simulated current location (DRIVER, ADMIN)")
    public ResponseEntity<DriverResponse> updateLocation(
            @PathVariable String id,
            @Valid @RequestBody LocationUpdateRequest request) {
        return ResponseEntity.ok(driverService.updateLocation(id, request));
    }

    @GetMapping("/available")
    @Operation(summary = "Eligible drivers: ONLINE in the service area; nearest first if pickup coordinates are given "
            + "(any authenticated user)")
    public ResponseEntity<List<DriverResponse>> getAvailableDrivers(
            @RequestParam String serviceArea,
            @RequestParam(required = false) Double pickupLat,
            @RequestParam(required = false) Double pickupLng) {
        return ResponseEntity.ok(driverService.getAvailableDrivers(serviceArea, pickupLat, pickupLng));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a driver (ADMIN). Not allowed while the driver is ON_RIDE.")
    public ResponseEntity<Void> deleteDriver(@PathVariable String id) {
        driverService.deleteDriver(id);
        return ResponseEntity.noContent().build();
    }
}

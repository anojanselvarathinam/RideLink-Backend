package com.ridelink.driver_vehicle_service.service;

import com.ridelink.driver_vehicle_service.dto.DriverRequest;
import com.ridelink.driver_vehicle_service.dto.DriverResponse;
import com.ridelink.driver_vehicle_service.dto.LocationUpdateRequest;
import com.ridelink.driver_vehicle_service.entity.AvailabilityStatus;
import com.ridelink.driver_vehicle_service.entity.Driver;
import com.ridelink.driver_vehicle_service.entity.VehicleType;
import com.ridelink.driver_vehicle_service.exception.DuplicateResourceException;
import com.ridelink.driver_vehicle_service.exception.InvalidOperationException;
import com.ridelink.driver_vehicle_service.exception.ResourceNotFoundException;
import com.ridelink.driver_vehicle_service.repository.DriverRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DriverServiceImplTest {

    private static final double JAFFNA_LAT = 9.6615;
    private static final double JAFFNA_LNG = 80.0255;

    @Mock
    private DriverRepository driverRepository;

    @InjectMocks
    private DriverServiceImpl driverService;

    private Driver driver;

    @BeforeEach
    void setUp() {
        driver = newDriver("d1", 1L, "WP-CAB-1234", AvailabilityStatus.OFFLINE, null, null);
    }

    private Driver newDriver(String id, Long userId, String vehicleNumber, AvailabilityStatus status,
                             Double lat, Double lng) {
        Driver d = new Driver();
        d.setId(id);
        d.setUserId(userId);
        d.setVehicleNumber(vehicleNumber);
        d.setVehicleType(VehicleType.CAR);
        d.setAvailabilityStatus(status);
        d.setServiceArea("Jaffna");
        d.setCurrentLat(lat);
        d.setCurrentLng(lng);
        return d;
    }

    private DriverRequest request(Long userId, String vehicleNumber) {
        DriverRequest r = new DriverRequest();
        r.setUserId(userId);
        r.setVehicleNumber(vehicleNumber);
        r.setVehicleType(VehicleType.CAR);
        r.setServiceArea("  Jaffna ");
        return r;
    }

    // ---------- createDriver ----------

    @Test
    void createDriver_ShouldSaveNormalisedDriverAsOffline() {
        when(driverRepository.existsByUserId(1L)).thenReturn(false);
        when(driverRepository.existsByVehicleNumber("WP-CAB-1234")).thenReturn(false);
        when(driverRepository.save(any(Driver.class))).thenAnswer(inv -> {
            Driver d = inv.getArgument(0);
            d.setId("generated-id");
            return d;
        });

        DriverResponse response = driverService.createDriver(request(1L, " wp-cab-1234 "));

        ArgumentCaptor<Driver> captor = ArgumentCaptor.forClass(Driver.class);
        verify(driverRepository).save(captor.capture());
        assertEquals("WP-CAB-1234", captor.getValue().getVehicleNumber());
        assertEquals("Jaffna", captor.getValue().getServiceArea());
        assertEquals(AvailabilityStatus.OFFLINE, captor.getValue().getAvailabilityStatus());
        assertEquals("generated-id", response.getId());
        assertEquals(AvailabilityStatus.OFFLINE, response.getAvailabilityStatus());
    }

    @Test
    void createDriver_WhenUserAlreadyHasProfile_ShouldThrowDuplicate() {
        when(driverRepository.existsByUserId(1L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> driverService.createDriver(request(1L, "WP-CAB-1234")));
        verify(driverRepository, never()).save(any());
    }

    @Test
    void createDriver_WhenVehicleNumberTaken_ShouldThrowDuplicate() {
        when(driverRepository.existsByUserId(1L)).thenReturn(false);
        when(driverRepository.existsByVehicleNumber("WP-CAB-1234")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> driverService.createDriver(request(1L, "WP-CAB-1234")));
        verify(driverRepository, never()).save(any());
    }

    // ---------- read ----------

    @Test
    void getDriverById_WhenDriverExists_ShouldReturnDriver() {
        when(driverRepository.findById("d1")).thenReturn(Optional.of(driver));

        DriverResponse response = driverService.getDriverById("d1");

        assertEquals("d1", response.getId());
        assertEquals("WP-CAB-1234", response.getVehicleNumber());
    }

    @Test
    void getDriverById_WhenDriverNotExists_ShouldThrowNotFound() {
        when(driverRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> driverService.getDriverById("missing"));
    }

    @Test
    void getAllDrivers_ShouldReturnAllMapped() {
        Driver second = newDriver("d2", 2L, "WP-CAB-5678", AvailabilityStatus.ONLINE, JAFFNA_LAT, JAFFNA_LNG);
        when(driverRepository.findAll()).thenReturn(List.of(driver, second));

        List<DriverResponse> result = driverService.getAllDrivers();

        assertEquals(2, result.size());
        assertEquals("d2", result.get(1).getId());
    }

    @Test
    void getAllDrivers_WhenNone_ShouldReturnEmptyList() {
        when(driverRepository.findAll()).thenReturn(List.of());

        assertTrue(driverService.getAllDrivers().isEmpty());
    }

    // ---------- availability ----------

    @Test
    void updateAvailability_GoOnlineWithLocation_ShouldSetOnline() {
        driver.setCurrentLat(JAFFNA_LAT);
        driver.setCurrentLng(JAFFNA_LNG);
        when(driverRepository.findById("d1")).thenReturn(Optional.of(driver));
        when(driverRepository.save(any(Driver.class))).thenAnswer(inv -> inv.getArgument(0));

        DriverResponse response = driverService.updateAvailability("d1", AvailabilityStatus.ONLINE);

        assertEquals(AvailabilityStatus.ONLINE, response.getAvailabilityStatus());
        verify(driverRepository).save(driver);
    }

    @Test
    void updateAvailability_GoOnlineWithoutLocation_ShouldThrowInvalidOperation() {
        when(driverRepository.findById("d1")).thenReturn(Optional.of(driver));

        assertThrows(InvalidOperationException.class,
                () -> driverService.updateAvailability("d1", AvailabilityStatus.ONLINE));
        verify(driverRepository, never()).save(any());
    }

    @Test
    void updateAvailability_GoOfflineWithoutLocation_ShouldSucceed() {
        driver.setAvailabilityStatus(AvailabilityStatus.ONLINE);
        when(driverRepository.findById("d1")).thenReturn(Optional.of(driver));
        when(driverRepository.save(any(Driver.class))).thenAnswer(inv -> inv.getArgument(0));

        DriverResponse response = driverService.updateAvailability("d1", AvailabilityStatus.OFFLINE);

        assertEquals(AvailabilityStatus.OFFLINE, response.getAvailabilityStatus());
    }

    @Test
    void updateAvailability_WhenDriverNotFound_ShouldThrowNotFound() {
        when(driverRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> driverService.updateAvailability("missing", AvailabilityStatus.OFFLINE));
    }

    // ---------- location ----------

    @Test
    void updateLocation_ShouldStoreCoordinates() {
        when(driverRepository.findById("d1")).thenReturn(Optional.of(driver));
        when(driverRepository.save(any(Driver.class))).thenAnswer(inv -> inv.getArgument(0));
        LocationUpdateRequest req = new LocationUpdateRequest();
        req.setCurrentLat(JAFFNA_LAT);
        req.setCurrentLng(JAFFNA_LNG);

        DriverResponse response = driverService.updateLocation("d1", req);

        assertEquals(JAFFNA_LAT, response.getCurrentLat());
        assertEquals(JAFFNA_LNG, response.getCurrentLng());
    }

    @Test
    void updateLocation_WhenDriverNotFound_ShouldThrowNotFound() {
        when(driverRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> driverService.updateLocation("missing", new LocationUpdateRequest()));
    }

    // ---------- eligible drivers ----------

    @Test
    void getAvailableDrivers_ShouldQueryOnlineDriversInTrimmedArea() {
        Driver online = newDriver("d2", 2L, "WP-CAB-5678", AvailabilityStatus.ONLINE, JAFFNA_LAT, JAFFNA_LNG);
        when(driverRepository.findByServiceAreaIgnoreCaseAndAvailabilityStatus("Jaffna", AvailabilityStatus.ONLINE))
                .thenReturn(List.of(online));

        List<DriverResponse> result = driverService.getAvailableDrivers(" Jaffna ", null, null);

        assertEquals(1, result.size());
        assertEquals("d2", result.get(0).getId());
    }

    @Test
    void getAvailableDrivers_WhenNoneEligible_ShouldReturnEmptyList() {
        when(driverRepository.findByServiceAreaIgnoreCaseAndAvailabilityStatus("Kandy", AvailabilityStatus.ONLINE))
                .thenReturn(List.of());

        assertTrue(driverService.getAvailableDrivers("Kandy", null, null).isEmpty());
    }

    @Test
    void getAvailableDrivers_WithPickup_ShouldOrderNearestFirst() {
        Driver far = newDriver("far", 2L, "WP-FAR-0001", AvailabilityStatus.ONLINE, 9.9, 80.2);
        Driver near = newDriver("near", 3L, "WP-NEAR-0002", AvailabilityStatus.ONLINE, 9.67, 80.03);
        when(driverRepository.findByServiceAreaIgnoreCaseAndAvailabilityStatus("Jaffna", AvailabilityStatus.ONLINE))
                .thenReturn(List.of(far, near));

        List<DriverResponse> result = driverService.getAvailableDrivers("Jaffna", JAFFNA_LAT, JAFFNA_LNG);

        assertEquals("near", result.get(0).getId());
        assertEquals("far", result.get(1).getId());
    }

    @Test
    void getAvailableDrivers_WhenServiceAreaBlank_ShouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> driverService.getAvailableDrivers("  ", null, null));
        verifyNoInteractions(driverRepository);
    }

    @Test
    void getAvailableDrivers_WhenOnlyOnePickupCoordinate_ShouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class,
                () -> driverService.getAvailableDrivers("Jaffna", JAFFNA_LAT, null));
        verifyNoInteractions(driverRepository);
    }

    // ---------- delete ----------

    @Test
    void deleteDriver_WhenOffline_ShouldDelete() {
        when(driverRepository.findById("d1")).thenReturn(Optional.of(driver));

        driverService.deleteDriver("d1");

        verify(driverRepository).deleteById("d1");
    }

    @Test
    void deleteDriver_WhenNotFound_ShouldThrowNotFound() {
        when(driverRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> driverService.deleteDriver("missing"));
        verify(driverRepository, never()).deleteById(any());
    }

    @Test
    void deleteDriver_WhenOnRide_ShouldThrowInvalidOperation() {
        driver.setAvailabilityStatus(AvailabilityStatus.ON_RIDE);
        when(driverRepository.findById("d1")).thenReturn(Optional.of(driver));

        assertThrows(InvalidOperationException.class, () -> driverService.deleteDriver("d1"));
        verify(driverRepository, never()).deleteById(any());
    }
}

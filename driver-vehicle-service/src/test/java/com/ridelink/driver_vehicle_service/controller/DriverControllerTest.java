package com.ridelink.driver_vehicle_service.controller;

import com.ridelink.driver_vehicle_service.dto.DriverResponse;
import com.ridelink.driver_vehicle_service.entity.AvailabilityStatus;
import com.ridelink.driver_vehicle_service.entity.VehicleType;
import com.ridelink.driver_vehicle_service.exception.DuplicateResourceException;
import com.ridelink.driver_vehicle_service.exception.GlobalExceptionHandler;
import com.ridelink.driver_vehicle_service.exception.InvalidOperationException;
import com.ridelink.driver_vehicle_service.exception.ResourceNotFoundException;
import com.ridelink.driver_vehicle_service.service.DriverService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-layer tests: controller + validation + exception mapping (security is covered separately). */
@ExtendWith(MockitoExtension.class)
class DriverControllerTest {

    @Mock
    private DriverService driverService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DriverController(driverService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private DriverResponse response(String id, AvailabilityStatus status) {
        return new DriverResponse(id, 1L, "WP-CAB-1234", VehicleType.CAR, status, null, null, "Jaffna");
    }

    private static final String VALID_BODY =
            "{\"userId\":1,\"vehicleNumber\":\"WP-CAB-1234\",\"vehicleType\":\"CAR\",\"serviceArea\":\"Jaffna\"}";

    // ---------- POST /api/drivers ----------

    @Test
    void createDriver_WithValidBody_ShouldReturn201() throws Exception {
        when(driverService.createDriver(any())).thenReturn(response("d1", AvailabilityStatus.OFFLINE));

        mockMvc.perform(post("/api/drivers").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("d1"))
                .andExpect(jsonPath("$.availabilityStatus").value("OFFLINE"));
    }

    @Test
    void createDriver_WithBlankVehicleNumber_ShouldReturn400WithFieldErrors() throws Exception {
        String body = "{\"userId\":1,\"vehicleNumber\":\"\",\"vehicleType\":\"CAR\",\"serviceArea\":\"Jaffna\"}";

        mockMvc.perform(post("/api/drivers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.vehicleNumber").exists());
        verifyNoInteractions(driverService);
    }

    @Test
    void createDriver_WithMissingFields_ShouldReturn400() throws Exception {
        mockMvc.perform(post("/api/drivers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.userId").exists())
                .andExpect(jsonPath("$.fieldErrors.vehicleType").exists())
                .andExpect(jsonPath("$.fieldErrors.serviceArea").exists());
    }

    @Test
    void createDriver_WithMalformedJson_ShouldReturn400() throws Exception {
        mockMvc.perform(post("/api/drivers").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createDriver_WithInvalidVehicleType_ShouldReturn400() throws Exception {
        String body = "{\"userId\":1,\"vehicleNumber\":\"WP-1\",\"vehicleType\":\"SPACESHIP\",\"serviceArea\":\"Jaffna\"}";

        mockMvc.perform(post("/api/drivers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createDriver_WhenDuplicate_ShouldReturn409() throws Exception {
        when(driverService.createDriver(any())).thenThrow(new DuplicateResourceException("already exists"));

        mockMvc.perform(post("/api/drivers").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("already exists"));
    }

    // ---------- GET ----------

    @Test
    void getDriverById_WhenFound_ShouldReturn200() throws Exception {
        when(driverService.getDriverById("d1")).thenReturn(response("d1", AvailabilityStatus.OFFLINE));

        mockMvc.perform(get("/api/drivers/d1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleNumber").value("WP-CAB-1234"));
    }

    @Test
    void getDriverById_WhenNotFound_ShouldReturn404() throws Exception {
        when(driverService.getDriverById("missing")).thenThrow(new ResourceNotFoundException("Driver not found"));

        mockMvc.perform(get("/api/drivers/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getAllDrivers_ShouldReturnList() throws Exception {
        when(driverService.getAllDrivers()).thenReturn(List.of(
                response("d1", AvailabilityStatus.OFFLINE), response("d2", AvailabilityStatus.ONLINE)));

        mockMvc.perform(get("/api/drivers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].id").value("d2"));
    }

    // ---------- PATCH availability ----------

    @Test
    void updateAvailability_WithValidStatus_ShouldReturn200() throws Exception {
        when(driverService.updateAvailability("d1", AvailabilityStatus.ONLINE))
                .thenReturn(response("d1", AvailabilityStatus.ONLINE));

        mockMvc.perform(patch("/api/drivers/d1/availability").param("status", "ONLINE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availabilityStatus").value("ONLINE"));
    }

    @Test
    void updateAvailability_WithInvalidStatus_ShouldReturn400() throws Exception {
        mockMvc.perform(patch("/api/drivers/d1/availability").param("status", "SLEEPING"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(driverService);
    }

    @Test
    void updateAvailability_WithoutLocation_ShouldReturn409() throws Exception {
        when(driverService.updateAvailability("d1", AvailabilityStatus.ONLINE))
                .thenThrow(new InvalidOperationException("Driver must have a current location before going ONLINE"));

        mockMvc.perform(patch("/api/drivers/d1/availability").param("status", "ONLINE"))
                .andExpect(status().isConflict());
    }

    // ---------- PATCH location ----------

    @Test
    void updateLocation_WithValidCoordinates_ShouldReturn200() throws Exception {
        when(driverService.updateLocation(eq("d1"), any()))
                .thenReturn(new DriverResponse("d1", 1L, "WP-CAB-1234", VehicleType.CAR,
                        AvailabilityStatus.OFFLINE, 9.66, 80.02, "Jaffna"));

        mockMvc.perform(patch("/api/drivers/d1/location").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentLat\":9.66,\"currentLng\":80.02}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentLat").value(9.66));
    }

    @Test
    void updateLocation_WithOutOfRangeLatitude_ShouldReturn400() throws Exception {
        mockMvc.perform(patch("/api/drivers/d1/location").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentLat\":123.0,\"currentLng\":80.02}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.currentLat").exists());
        verifyNoInteractions(driverService);
    }

    // ---------- GET available ----------

    @Test
    void getAvailableDrivers_ShouldReturnEligibleDrivers() throws Exception {
        when(driverService.getAvailableDrivers("Jaffna", null, null))
                .thenReturn(List.of(response("d1", AvailabilityStatus.ONLINE)));

        mockMvc.perform(get("/api/drivers/available").param("serviceArea", "Jaffna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getAvailableDrivers_WithPickupCoordinates_ShouldPassThem() throws Exception {
        when(driverService.getAvailableDrivers("Jaffna", 9.66, 80.02)).thenReturn(List.of());

        mockMvc.perform(get("/api/drivers/available")
                        .param("serviceArea", "Jaffna").param("pickupLat", "9.66").param("pickupLng", "80.02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getAvailableDrivers_WithoutServiceArea_ShouldReturn400() throws Exception {
        mockMvc.perform(get("/api/drivers/available"))
                .andExpect(status().isBadRequest());
    }

    // ---------- DELETE ----------

    @Test
    void deleteDriver_WhenFound_ShouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/drivers/d1")).andExpect(status().isNoContent());
        verify(driverService).deleteDriver("d1");
    }

    @Test
    void deleteDriver_WhenNotFound_ShouldReturn404() throws Exception {
        doThrow(new ResourceNotFoundException("Driver not found")).when(driverService).deleteDriver("missing");

        mockMvc.perform(delete("/api/drivers/missing")).andExpect(status().isNotFound());
    }

    @Test
    void deleteDriver_WhenOnRide_ShouldReturn409() throws Exception {
        doThrow(new InvalidOperationException("on a ride")).when(driverService).deleteDriver("d1");

        mockMvc.perform(delete("/api/drivers/d1")).andExpect(status().isConflict());
    }
}

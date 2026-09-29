package com.ridelink.driver_vehicle_service.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoUtilsTest {

    @Test
    void distanceKm_SamePoint_ShouldBeZero() {
        assertEquals(0.0, GeoUtils.distanceKm(9.66, 80.02, 9.66, 80.02), 1e-9);
    }

    @Test
    void distanceKm_ColomboToJaffna_ShouldBeAboutThreeHundredKm() {
        double km = GeoUtils.distanceKm(6.9271, 79.8612, 9.6615, 80.0255);
        assertTrue(km > 295 && km < 315, "expected ~304 km but was " + km);
    }

    @Test
    void distanceKm_ShouldBeSymmetric() {
        double ab = GeoUtils.distanceKm(6.9271, 79.8612, 9.6615, 80.0255);
        double ba = GeoUtils.distanceKm(9.6615, 80.0255, 6.9271, 79.8612);
        assertEquals(ab, ba, 1e-9);
    }
}

package com.mealbridge.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoUtilsTest {
    @Test void samePointIsZero() {
        assertEquals(0.0, GeoUtils.haversineKm(12.9, 80.1, 12.9, 80.1), 1e-9);
    }
    @Test void chennaiToBengaluruIsAbout290Km() {
        double d = GeoUtils.haversineKm(13.0827, 80.2707, 12.9716, 77.5946);
        assertTrue(d > 280 && d < 300, "was " + d);
    }
}

package com.example.gps.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoUtilsTest {

    @Test
    void haversine_samePoint_isZero() {
        assertEquals(0.0, GeoUtils.haversine(21.0, 105.0, 21.0, 105.0), 1e-6);
    }

    @Test
    void haversine_oneDegreeLonAtEquator_isAboutMeridianLength() {
        // 1 do kinh tuyen tai xich dao ~ 111.19 km
        double d = GeoUtils.haversine(0.0, 0.0, 0.0, 1.0);
        assertEquals(111_195.0, d, 50.0);
    }

    @Test
    void haversine_isSymmetric() {
        double ab = GeoUtils.haversine(21.0, 105.0, 21.01, 105.02);
        double ba = GeoUtils.haversine(21.01, 105.02, 21.0, 105.0);
        assertEquals(ab, ba, 1e-9);
    }

    @Test
    void localEastNorth_roundTrip_returnsOriginal() {
        double refLat = 21.0211;
        double refLon = 105.7906;
        double lat = 21.0305;
        double lon = 105.7825;

        double[] en = GeoUtils.toLocalEastNorth(lat, lon, refLat, refLon);
        double[] back = GeoUtils.fromLocalEastNorth(en[0], en[1], refLat, refLon);

        assertEquals(lat, back[0], 1e-7);
        assertEquals(lon, back[1], 1e-7);
    }

    @Test
    void localEastNorth_northIsPositiveWhenLatIncreases() {
        double[] en = GeoUtils.toLocalEastNorth(21.01, 105.0, 21.0, 105.0);
        assertTrue(en[1] > 0, "Bac phai duong khi vi do tang");
        assertEquals(0.0, en[0], 1e-6, "Dong xap xi 0 khi kinh do khong doi");
    }
}

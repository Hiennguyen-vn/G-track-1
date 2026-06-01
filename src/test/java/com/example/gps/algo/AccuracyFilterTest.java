package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AccuracyFilterTest {

    private List<GpsPoint> sample() {
        return List.of(
                point(21.0, 105.0, 0, 1.0),    // tot
                point(21.0, 105.0, 10, 8.0),   // HDOP kem -> loai
                point(21.0, 105.0, 20, 2.0),   // tot
                point(21.0, 105.0, 30, null)   // khong co HDOP
        );
    }

    @Test
    void removesHighHdop_keepsUnknownByDefault() {
        AccuracyFilter filter = new AccuracyFilter(5.0);
        List<GpsPoint> out = filter.filter(sample());

        assertEquals(1, filter.getRemovedCount());
        assertEquals(3, out.size()); // giu 1.0, 2.0 va null
    }

    @Test
    void dropUnknownTrue_alsoRemovesNullHdop() {
        AccuracyFilter filter = new AccuracyFilter(5.0, true);
        List<GpsPoint> out = filter.filter(sample());

        assertEquals(2, filter.getRemovedCount()); // 8.0 va null
        assertEquals(2, out.size());
    }

    @Test
    void boundaryHdopEqualToThreshold_isKept() {
        AccuracyFilter filter = new AccuracyFilter(5.0);
        List<GpsPoint> out = filter.filter(List.of(point(21.0, 105.0, 0, 5.0)));
        assertEquals(1, out.size());
        assertEquals(0, filter.getRemovedCount());
    }
}

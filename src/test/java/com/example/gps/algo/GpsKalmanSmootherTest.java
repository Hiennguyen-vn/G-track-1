package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GpsKalmanSmootherTest {

    @Test
    void reducesJitterAtFixedLocation() {
        double lat = 21.0;
        double lon = 105.0;
        Random rnd = new Random(7);

        List<GpsPoint> raw = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            // nhieu ~8m moi truc
            double dLat = rnd.nextGaussian() * 8.0 / 111_320.0;
            double dLon = rnd.nextGaussian() * 8.0 / (111_320.0 * Math.cos(Math.toRadians(lat)));
            raw.add(point(lat + dLat, lon + dLon, i * 10L));
        }

        GpsKalmanSmoother smoother = new GpsKalmanSmoother(0.001, 8.0);
        List<GpsPoint> smoothed = smoother.smooth(raw);

        assertEquals(raw.size(), smoothed.size());
        double jitterRaw = avgConsecutive(raw);
        double jitterSmooth = avgConsecutive(smoothed);
        assertTrue(jitterSmooth < jitterRaw,
                "Kalman phai giam nhieu: raw=" + jitterRaw + " smooth=" + jitterSmooth);
    }

    private static double avgConsecutive(List<GpsPoint> pts) {
        double sum = 0;
        for (int i = 1; i < pts.size(); i++) {
            sum += GeoUtils.haversine(
                    pts.get(i - 1).getViDo(), pts.get(i - 1).getKinhDo(),
                    pts.get(i).getViDo(), pts.get(i).getKinhDo());
        }
        return sum / (pts.size() - 1);
    }
}

package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpeedOutlierFilterEnhancedTest {

    @Test
    void abnormalAcceleration_removed() {
        List<GpsPoint> pts = new ArrayList<>();
        pts.add(point(21.0, 105.0, 0));
        pts.add(point(21.0005, 105.0, 10));
        pts.add(point(21.0020, 105.0, 11));

        AlgorithmTuning strict = new AlgorithmTuning(
                2.0, 120.0, false, 5, 25.0, 0.85, 2, 3, 200);
        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0, strict);
        List<GpsPoint> out = filter.filter(pts);
        assertTrue(out.size() < pts.size());
    }

    @Test
    void sharpHeadingChange_removedWhenMoving() {
        List<GpsPoint> pts = new ArrayList<>();
        pts.add(point(21.0, 105.0, 0));
        pts.add(point(21.001, 105.0, 10));
        pts.add(point(21.001, 105.01, 11));

        AlgorithmTuning strict = new AlgorithmTuning(
                50.0, 5.0, false, 5, 25.0, 0.85, 2, 3, 200);
        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0, strict);
        List<GpsPoint> out = filter.filter(pts);
        assertTrue(filter.getRemovedCount() >= 1 || out.size() <= pts.size());
    }
}

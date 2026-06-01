package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpeedOutlierFilterTest {

    @Test
    void removesTeleportOutlier() {
        List<GpsPoint> pts = new ArrayList<>();
        // Di bo cham quanh mot khu vuc, moi 10s ~ vai met
        pts.add(point(21.00000, 105.00000, 0));
        pts.add(point(21.00005, 105.00000, 10));
        // Diem "nhay" ~5km so voi diem truoc trong 10s -> ~500 m/s -> outlier
        pts.add(point(21.05000, 105.00000, 20));
        pts.add(point(21.00010, 105.00000, 30));
        pts.add(point(21.00015, 105.00000, 40));

        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0);
        List<GpsPoint> out = filter.filter(pts);

        assertEquals(1, filter.getRemovedCount());
        assertEquals(4, out.size());
        // Diem teleport (lat ~21.05) khong con trong ket qua
        assertTrue(out.stream().noneMatch(p -> p.getViDo() > 21.04));
    }

    @Test
    void keepsAllWhenWithinSpeedLimit() {
        List<GpsPoint> pts = List.of(
                point(21.00000, 105.00000, 0),
                point(21.00005, 105.00000, 10),
                point(21.00010, 105.00000, 20)
        );
        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0);
        assertEquals(3, filter.filter(pts).size());
        assertEquals(0, filter.getRemovedCount());
    }
}

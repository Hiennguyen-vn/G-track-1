package com.example.gps.algo;

import com.example.gps.domain.DeviceTrack;
import com.example.gps.domain.TrackPartitioner;
import com.example.gps.model.GpsPoint;
import com.example.gps.service.FrequentPlacesPipeline;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.T0;
import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests cho edge cases GPS: teleport, drift, timestamp loi, multi-device.
 */
class GpsTrajectoryRegressionTest {

    @Test
    void teleportJump_removedBySpeedFilter() {
        List<GpsPoint> pts = new ArrayList<>();
        pts.add(point(21.0, 105.0, 0));
        pts.add(point(21.0, 105.0001, 10));
        pts.add(point(21.05, 105.0, 20));
        pts.add(point(21.0, 105.0002, 30));

        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0);
        List<GpsPoint> out = filter.filter(pts);
        assertTrue(out.stream().noneMatch(p -> p.getViDo() > 21.04));
    }

    @Test
    void stationaryDrift_reducedByDriftFilter() {
        List<GpsPoint> pts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            pts.add(point(21.0, 105.0, i * 10L));
        }
        pts.add(point(21.0004, 105.0004, 200));

        StationaryDriftFilter drift = new StationaryDriftFilter(5, 25.0);
        List<GpsPoint> out = drift.filter(pts);
        assertTrue(out.size() < pts.size());
        assertEquals(1, drift.getRemovedCount());
    }

    @Test
    void duplicateTimestamps_handledSafely() {
        List<GpsPoint> pts = new ArrayList<>();
        GpsPoint a = point(21.0, 105.0, 0);
        GpsPoint b = point(21.0001, 105.0, 0);
        GpsPoint c = point(21.0002, 105.0, 10);
        pts.add(a);
        pts.add(b);
        pts.add(c);

        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0);
        List<GpsPoint> out = filter.filter(pts);
        assertTrue(out.size() >= 1);
        assertTrue(filter.getRemovedCount() >= 1);
    }

    @Test
    void outOfOrderPoints_sortedAndProcessed() {
        List<GpsPoint> pts = List.of(
                point(21.0002, 105.0, 20),
                point(21.0, 105.0, 0),
                point(21.0001, 105.0, 10)
        );
        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0);
        assertEquals(3, filter.filter(pts).size());
    }

    @Test
    void longGpsGap_doesNotFalsePositiveTeleport() {
        List<GpsPoint> pts = List.of(
                point(21.0, 105.0, 0),
                point(21.01, 105.01, 3600)
        );
        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0);
        assertEquals(2, filter.filter(pts).size());
    }

    @Test
    void sparseSampling_stillDetectsStayPoints() {
        List<GpsPoint> pts = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            pts.add(point(21.0, 105.0, i * 120L));
        }
        FrequentPlacesPipeline.Params params = new FrequentPlacesPipeline.Params(
                5.0, 30.0, 0.01, 8.0, 80.0, 600, 100.0, 2, true);
        var result = new FrequentPlacesPipeline(params).run(pts);
        assertTrue(result.stayPoints().size() >= 1);
    }

    @Test
    void multiDevice_noContamination() {
        List<GpsPoint> pts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            GpsPoint a = point(21.0, 105.0, i * 10L);
            a.setMaDoiTuong("device-a");
            pts.add(a);
            GpsPoint b = point(22.0, 106.0, i * 10L);
            b.setMaDoiTuong("device-b");
            pts.add(b);
        }
        List<DeviceTrack> tracks = TrackPartitioner.partition(pts);
        assertEquals(2, tracks.size());
        assertTrue(tracks.stream().allMatch(t -> t.toGpsPoints().size() == 10));
    }

    @Test
    void missingCoordinates_removed() {
        GpsPoint bad = new GpsPoint();
        bad.setThoiGian(T0);
        bad.setViDo(999);
        bad.setKinhDo(105.0);

        SpeedOutlierFilter filter = new SpeedOutlierFilter(30.0);
        assertTrue(filter.filter(List.of(bad)).isEmpty());
    }
}

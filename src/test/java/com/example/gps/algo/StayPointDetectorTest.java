package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.util.GeoUtils;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StayPointDetectorTest {

    @Test
    void detectsSingleStayThenLeaves() {
        List<GpsPoint> pts = new ArrayList<>();
        double lat = 21.0;
        double lon = 105.0;
        // 20 diem trong ban kinh nho tai A, cach nhau 60s -> kéo dài 19 phut
        for (int i = 0; i < 20; i++) {
            double dLat = (i % 3) * 0.00002; // ~ toi da ~4m
            double dLon = (i % 2) * 0.00002;
            pts.add(point(lat + dLat, lon + dLon, i * 60L));
        }
        // Roi di xa ~1.3km
        pts.add(point(21.01, 105.01, 20 * 60L));

        StayPointDetector detector = new StayPointDetector(50.0, 15 * 60);
        List<StayPoint> stays = detector.detect(pts);

        assertEquals(1, stays.size(), "Phai phat hien dung 1 diem dung");
        StayPoint sp = stays.get(0);
        assertTrue(sp.getDwellMinutes() >= 15, "Thoi gian luu tru phai >= 15 phut");
        assertTrue(GeoUtils.haversine(sp.getLat(), sp.getLon(), lat, lon) < 50,
                "Diem dung phai gan vi tri A");
    }

    @Test
    void noStayWhenAlwaysMoving() {
        List<GpsPoint> pts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            pts.add(point(21.0 + i * 0.001, 105.0, i * 60L)); // moi buoc ~111m
        }
        StayPointDetector detector = new StayPointDetector(50.0, 15 * 60);
        assertTrue(detector.detect(pts).isEmpty(), "Khong dung yen -> khong co diem dung");
    }
}

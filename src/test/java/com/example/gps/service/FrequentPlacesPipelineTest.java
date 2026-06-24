package com.example.gps.service;

import com.example.gps.model.GpsPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrequentPlacesPipelineTest {

    /** Sinh nhieu diem quanh (lat, lon) trong khoang thoi gian de tao 1 diem dung. */
    private void addStay(List<GpsPoint> out, double lat, double lon,
                         long startSec, int count) {
        for (int i = 0; i < count; i++) {
            double dLat = (i % 3) * 0.00001;   // ~1m
            double dLon = (i % 2) * 0.00001;
            out.add(point(lat + dLat, lon + dLon, startSec + i * 10L));
        }
    }

    @Test
    void endToEnd_findsOneFrequentLocationVisitedTwice() {
        List<GpsPoint> pts = new ArrayList<>();
        double lat = 21.0;
        double lon = 105.0;

        // Lan ghe 1: ~20 phut tai A (120 diem x 10s = 1200s)
        addStay(pts, lat, lon, 0, 120);

        // Di chuyen xa: ~5km ra khoi vung 80m trong ~30 phut (du de StayPoint 1 ket thuc)
        // Them nhieu diem di chuyen de Kalman khong smooth ve A
        for (int k = 0; k < 18; k++) {
            pts.add(point(21.01 + k * 0.003, 105.01 + k * 0.003, 1300 + k * 100L));
        }

        // Lan ghe 2: ~20 phut tai A (bat dau sau 4000s)
        addStay(pts, lat, lon, 5000, 120);

        FrequentPlacesPipeline pipeline =
                new FrequentPlacesPipeline(FrequentPlacesPipeline.Params.defaults());
        FrequentPlacesPipeline.Result r = pipeline.run(pts);

        assertEquals(1, r.locations().size(), "Phai tim ra dung 1 dia diem thuong den");
        assertEquals(2, r.locations().get(0).getVisitCount(), "Dia diem do duoc ghe 2 lan");
        assertTrue(r.stayPoints().size() >= 2);
    }

    @Test
    void emptyInput_returnsEmptyResult() {
        FrequentPlacesPipeline pipeline =
                new FrequentPlacesPipeline(FrequentPlacesPipeline.Params.defaults());
        FrequentPlacesPipeline.Result r = pipeline.run(List.of());
        assertEquals(0, r.rawCount());
        assertTrue(r.locations().isEmpty());
    }
}

package com.example.gps.service;

import com.example.gps.model.GpsPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TrackAnalysisServiceTest {

    private void addStay(List<GpsPoint> out, double lat, double lon,
                         long startSec, int count, String deviceId) {
        for (int i = 0; i < count; i++) {
            GpsPoint p = point(lat + i * 0.00001, lon + i * 0.00001, startSec + i * 10L);
            p.setMaDoiTuong(deviceId);
            out.add(p);
        }
    }

    @Test
    void analyzeAll_returnsSeparateResultsPerDevice() {
        List<GpsPoint> pts = new ArrayList<>();
        addStay(pts, 21.0, 105.0, 0, 120, "device-a");
        addStay(pts, 21.1, 105.1, 0, 120, "device-b");

        FrequentPlacesPipeline pipeline =
                new FrequentPlacesPipeline(FrequentPlacesPipeline.Params.defaults());
        TrackAnalysisService service = new TrackAnalysisService(pipeline);

        List<TrackAnalysisService.DeviceResult> results = service.analyzeAll(pts);

        assertEquals(2, results.size());
        assertEquals("device-a", results.get(0).deviceId());
        assertEquals("device-b", results.get(1).deviceId());
        assertEquals(120, results.get(0).result().rawCount());
        assertEquals(120, results.get(1).result().rawCount());
    }
}

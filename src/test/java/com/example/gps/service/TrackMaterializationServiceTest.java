package com.example.gps.service;

import com.example.gps.infra.persistence.NoopTrackPersistence;
import com.example.gps.infra.persistence.TrackPersistence;
import com.example.gps.model.GpsPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class TrackMaterializationServiceTest {

    @Test
    void noopPersistence_doesNotMaterialize() {
        TrackMaterializationService service = new TrackMaterializationService(new NoopTrackPersistence());
        assertFalse(service.isPersistenceEnabled());

        List<GpsPoint> pts = new ArrayList<>();
        addStay(pts, "device-a", 0, 10);
        FrequentPlacesPipeline.Result result =
                new FrequentPlacesPipeline(FrequentPlacesPipeline.Params.defaults())
                        .run(pts);

        service.materialize("device-a", pts, result, "MAC_DINH");
        // Khong nem exception — noop
    }

    @Test
    void materialize_callsPersistence() {
        AtomicInteger saveCount = new AtomicInteger();
        AtomicInteger materializeCount = new AtomicInteger();

        TrackPersistence persistence = new TrackPersistence() {
            @Override
            public boolean isAvailable() { return true; }

            @Override
            public void saveRawPoints(String deviceKey, List<GpsPoint> rawPoints) {
                saveCount.incrementAndGet();
            }

            @Override
            public long materializePipelineResult(String deviceKey,
                                                  FrequentPlacesPipeline.Result result,
                                                  String vehicleProfile) {
                materializeCount.incrementAndGet();
                return 1L;
            }

            @Override
            public List<com.example.gps.infra.persistence.StoredFrequentLocation>
            findLocationsByDevice(String deviceKey) {
                return List.of();
            }

            @Override
            public List<com.example.gps.infra.persistence.StoredFrequentLocation>
            findNearbyLocations(String deviceKey, double lat, double lon, double radiusMeters) {
                return List.of();
            }

            @Override
            public List<com.example.gps.infra.persistence.StoredFrequentRoute>
            findRoutesByDevice(String deviceKey) {
                return List.of();
            }

            @Override
            public java.util.Optional<Long> latestRunId(String deviceKey) {
                return java.util.Optional.empty();
            }
        };

        TrackMaterializationService service = new TrackMaterializationService(persistence);
        List<GpsPoint> pts = new ArrayList<>();
        addStay(pts, "device-a", 0, 10);
        FrequentPlacesPipeline.Result result =
                new FrequentPlacesPipeline(FrequentPlacesPipeline.Params.defaults()).run(pts);

        service.materialize("device-a", pts, result, "MAC_DINH");

        assertEquals(1, saveCount.get());
        assertEquals(1, materializeCount.get());
    }

    private void addStay(List<GpsPoint> out, String deviceId, long startSec, int count) {
        for (int i = 0; i < count; i++) {
            GpsPoint p = point(21.0 + i * 0.00001, 105.0, startSec + i * 10L);
            p.setMaDoiTuong(deviceId);
            out.add(p);
        }
    }
}

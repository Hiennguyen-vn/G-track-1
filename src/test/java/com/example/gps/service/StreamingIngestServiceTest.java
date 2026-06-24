package com.example.gps.service;

import com.example.gps.api.dto.DevicePipelineResponse;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.streaming.InMemoryTrackSessionStore;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StreamingIngestServiceTest {

    private StreamingIngestService newService() {
        return new StreamingIngestService(
                new InMemoryTrackSessionStore(10_000),
                (lat, lon) -> null,
                new TrackMaterializationService(new com.example.gps.infra.persistence.NoopTrackPersistence()));
    }

    private void addStay(List<GpsPoint> out, double lat, double lon, long startSec, int count) {
        for (int i = 0; i < count; i++) {
            out.add(point(lat + i * 0.00001, lon + i * 0.00001, startSec + i * 10L));
        }
    }

    @Test
    void ingest_buildsBufferAndSessionState() {
        StreamingIngestService service = newService();
        GpsPoint p = point(21.0, 105.0, 0);
        p.setMaDoiTuong("device-stream");

        service.ingestPoint("device-stream", p, VehicleProfile.MAC_DINH);
        StreamingIngestService.SessionSnapshot snapshot =
                service.getSessionSnapshot("device-stream");

        assertNotNull(snapshot);
        assertEquals(1, snapshot.bufferSize());
        assertEquals(1, snapshot.totalIngested());
    }

    @Test
    void recompute_runsPipelineOnBufferedPoints() {
        StreamingIngestService service = newService();
        List<GpsPoint> pts = new ArrayList<>();
        addStay(pts, 21.0, 105.0, 0, 120);
        for (int k = 0; k < 18; k++) {
            pts.add(point(21.01 + k * 0.003, 105.01 + k * 0.003, 1300 + k * 100L));
        }
        addStay(pts, 21.0, 105.0, 5000, 120);

        for (GpsPoint p : pts) {
            p.setMaDoiTuong("device-stream");
            service.ingestPoint("device-stream", p, VehicleProfile.MAC_DINH);
        }

        DevicePipelineResponse response = service.recompute("device-stream", false);
        assertEquals("device-stream", response.deviceId());
        assertTrue(response.frequentLocationCount() >= 1);
    }
}

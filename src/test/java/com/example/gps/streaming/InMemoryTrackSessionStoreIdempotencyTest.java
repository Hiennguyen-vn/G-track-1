package com.example.gps.streaming;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.VehicleProfile;
import org.junit.jupiter.api.Test;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryTrackSessionStoreIdempotencyTest {

    @Test
    void duplicateIngest_rejected() {
        InMemoryTrackSessionStore store = new InMemoryTrackSessionStore(1000);
        GpsPoint p = point(21.0, 105.0, 0);
        p.setMaDoiTuong("dev-1");

        TrackSessionStore.IngestResult first = store.ingest("dev-1", p, VehicleProfile.MAC_DINH);
        TrackSessionStore.IngestResult second = store.ingest("dev-1", p, VehicleProfile.MAC_DINH);

        assertTrue(first.accepted());
        assertFalse(second.accepted());
        assertTrue(second.isDuplicate());
        assertEquals(1, store.get("dev-1").orElseThrow().bufferSize());
        assertEquals(1, store.stats().duplicateIngests());
    }
}

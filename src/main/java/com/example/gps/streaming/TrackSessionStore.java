package com.example.gps.streaming;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.service.FrequentPlacesPipeline;

import java.util.List;
import java.util.Optional;

/**
 * Luu tru session theo device cho xu ly streaming.
 */
public interface TrackSessionStore {

    record IngestResult(
            List<StayPoint> emittedStayPoints,
            boolean accepted,
            boolean isDuplicate) {
        public static IngestResult accepted(List<StayPoint> emitted) {
            return new IngestResult(emitted, true, false);
        }

        public static IngestResult rejectedDuplicate() {
            return new IngestResult(List.of(), false, true);
        }
    }

    record SessionStoreStats(
            int activeSessions,
            long duplicateIngests,
            long bufferTrims,
            long sessionEvictions) {
    }

    DeviceSessionState getOrCreate(String deviceId, VehicleProfile profile);

    Optional<DeviceSessionState> get(String deviceId);

    /** Ingest mot diem — idempotent theo device + timestamp + toa do. */
    IngestResult ingest(String deviceId, GpsPoint point, VehicleProfile profile);

    IngestResult ingestBatch(String deviceId, List<GpsPoint> points, VehicleProfile profile);

    void clear(String deviceId);

    List<String> activeDeviceIds();

    OnlineStayPointDetector newOnlineDetector(FrequentPlacesPipeline.Params params);

    default SessionStoreStats stats() {
        return new SessionStoreStats(0, 0, 0, 0);
    }
}

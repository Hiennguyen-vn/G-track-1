package com.example.gps.service;

import com.example.gps.api.dto.DevicePipelineResponse;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.streaming.DeviceSessionState;
import com.example.gps.streaming.TrackSessionStore;

import java.util.List;

/**
 * Application service cho ingest streaming va recompute tren session buffer.
 */
public class StreamingIngestService {

    private final TrackSessionStore sessionStore;
    private final GeocodingService geocodingService;
    private final TrackMaterializationService materializationService;

    public StreamingIngestService(TrackSessionStore sessionStore,
                                  GeocodingService geocodingService,
                                  TrackMaterializationService materializationService) {
        this.sessionStore = sessionStore;
        this.geocodingService = geocodingService;
        this.materializationService = materializationService;
    }

    public record IngestResult(
            String deviceId,
            boolean accepted,
            boolean duplicate,
            int bufferSize,
            int totalIngested,
            int newStayPoints,
            List<StayPoint> emittedStayPoints,
            String message) {
    }

    public record SessionSnapshot(
            String deviceId,
            String vehicleProfile,
            int bufferSize,
            int totalIngested,
            int incrementalStayPointCount,
            int activeClusterSize,
            boolean hasActiveCluster,
            int recomputeCount,
            String lastIngestTime,
            long duplicateIngests) {
    }

    public record DeviceSignalHealthSnapshot(
            String deviceId,
            SignalHealthAnalyzer.Summary summary,
            int bufferSize,
            int incrementalStayPointCount,
            boolean hasActiveCluster) {
    }

    public IngestResult ingestPoint(String deviceId, GpsPoint point, VehicleProfile profile) {
        if (point == null) {
            return new IngestResult(deviceId, false, false, 0, 0, 0, List.of(), "Diem GPS null");
        }
        TrackSessionStore.IngestResult storeResult = sessionStore.ingest(deviceId, point, profile);
        if (storeResult.isDuplicate()) {
            DeviceSessionState session = sessionStore.getOrCreate(deviceId, profile);
            return new IngestResult(deviceId, false, true,
                    session.bufferSize(), session.totalIngested(), 0, List.of(),
                    "Duplicate ingest — bo qua");
        }
        DeviceSessionState session = sessionStore.getOrCreate(deviceId, profile);
        return new IngestResult(
                session.deviceId(),
                true,
                false,
                session.bufferSize(),
                session.totalIngested(),
                storeResult.emittedStayPoints().size(),
                storeResult.emittedStayPoints(),
                null);
    }

    public IngestResult ingestBatch(String deviceId, List<GpsPoint> points, VehicleProfile profile) {
        if (points == null || points.isEmpty()) {
            return new IngestResult(deviceId, false, false, 0, 0, 0, List.of(), "Danh sach rong");
        }
        TrackSessionStore.IngestResult storeResult = sessionStore.ingestBatch(deviceId, points, profile);
        DeviceSessionState session = sessionStore.getOrCreate(deviceId, profile);
        if (!storeResult.accepted()) {
            return new IngestResult(deviceId, false, true,
                    session.bufferSize(), session.totalIngested(), 0, List.of(),
                    "Tat ca diem trung lap");
        }
        return new IngestResult(
                session.deviceId(),
                true,
                false,
                session.bufferSize(),
                session.totalIngested(),
                storeResult.emittedStayPoints().size(),
                storeResult.emittedStayPoints(),
                null);
    }

    public SessionSnapshot getSessionSnapshot(String deviceId) {
        return sessionStore.get(deviceId)
                .map(this::toSnapshot)
                .orElse(null);
    }

    public DevicePipelineResponse recompute(String deviceId, boolean persist) {
        DeviceSessionState session = sessionStore.get(deviceId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Khong tim thay session cho device: " + deviceId));

        List<GpsPoint> buffer = session.snapshotBuffer();
        if (buffer.isEmpty()) {
            throw new IllegalArgumentException("Session buffer rong — chua co diem nao");
        }

        session.flushOnline();

        FrequentPlacesPipeline pipeline =
                FrequentPlacesPipeline.forVehicle(session.vehicleProfile(), geocodingService);
        FrequentPlacesPipeline.Result result = pipeline.run(buffer, deviceId);
        session.onRecomputed();

        if (persist) {
            if (!materializationService.isPersistenceEnabled()) {
                throw new IllegalStateException(
                        "Persistence chua duoc bat. Dat persistence.enabled=true.");
            }
            materializationService.materialize(deviceId, buffer, result,
                    session.vehicleProfile().name());
        }

        return DevicePipelineResponse.from(
                deviceId, result, SignalHealthAnalyzer.analyze(buffer, result.stayPoints()));
    }

    public void clearSession(String deviceId) {
        sessionStore.clear(deviceId);
    }

    public List<String> activeDevices() {
        return sessionStore.activeDeviceIds();
    }

    public DeviceSignalHealthSnapshot getSignalHealth(String deviceId) {
        DeviceSessionState session = sessionStore.get(deviceId).orElse(null);
        if (session == null) {
            return null;
        }
        List<GpsPoint> buffer = session.snapshotBuffer();
        List<StayPoint> incremental = session.snapshotIncrementalStayPoints();
        return new DeviceSignalHealthSnapshot(
                session.deviceId(),
                SignalHealthAnalyzer.analyze(buffer, incremental),
                session.bufferSize(),
                session.incrementalStayPointCount(),
                session.hasActiveCluster());
    }

    private SessionSnapshot toSnapshot(DeviceSessionState session) {
        long dup = sessionStore.stats().duplicateIngests();
        return new SessionSnapshot(
                session.deviceId(),
                session.vehicleProfile().name(),
                session.bufferSize(),
                session.totalIngested(),
                session.incrementalStayPointCount(),
                session.activeClusterSize(),
                session.hasActiveCluster(),
                session.recomputeCount(),
                session.lastIngestTime() == null ? null : session.lastIngestTime().toString(),
                dup);
    }
}

package com.example.gps.streaming;

import com.example.gps.infra.persistence.DeviceKeyResolver;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.service.FrequentPlacesPipeline;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Session store trong bo nho — TTL, idempotency, eviction metrics.
 */
public class InMemoryTrackSessionStore implements TrackSessionStore {

    private final int maxBufferPoints;
    private final Duration sessionTtl;
    private final SessionStoreMetrics metrics;
    private final Map<String, DeviceSessionState> sessions = new ConcurrentHashMap<>();
    private final Map<String, Set<IngestEventKey>> seenEvents = new ConcurrentHashMap<>();
    private final Map<String, Instant> lastAccess = new ConcurrentHashMap<>();

    private volatile long duplicateIngests;
    private volatile long bufferTrims;
    private volatile long sessionEvictions;

    public InMemoryTrackSessionStore(int maxBufferPoints) {
        this(maxBufferPoints, Duration.ofHours(24), SessionStoreMetrics.NOOP);
    }

    public InMemoryTrackSessionStore(int maxBufferPoints, Duration sessionTtl,
                                     SessionStoreMetrics metrics) {
        this.maxBufferPoints = maxBufferPoints;
        this.sessionTtl = sessionTtl;
        this.metrics = metrics == null ? SessionStoreMetrics.NOOP : metrics;
    }

    @Override
    public DeviceSessionState getOrCreate(String deviceId, VehicleProfile profile) {
        evictExpiredSessions();
        String key = DeviceKeyResolver.normalize(deviceId);
        lastAccess.put(key, Instant.now());
        return sessions.computeIfAbsent(key, id -> new DeviceSessionState(
                id,
                profile,
                newOnlineDetector(profile.toParams())));
    }

    @Override
    public Optional<DeviceSessionState> get(String deviceId) {
        String key = DeviceKeyResolver.normalize(deviceId);
        lastAccess.put(key, Instant.now());
        return Optional.ofNullable(sessions.get(key));
    }

    @Override
    public IngestResult ingest(String deviceId, GpsPoint point, VehicleProfile profile) {
        if (point == null) {
            return IngestResult.rejectedDuplicate();
        }
        String key = DeviceKeyResolver.normalize(deviceId);
        if (isDuplicate(key, point)) {
            duplicateIngests++;
            metrics.recordDuplicateIngest();
            return IngestResult.rejectedDuplicate();
        }
        if (point.getMaDoiTuong() == null || point.getMaDoiTuong().isBlank()) {
            point.setMaDoiTuong(key);
        }
        markSeen(key, point);
        DeviceSessionState session = getOrCreate(deviceId, profile);
        int before = session.bufferSize();
        List<com.example.gps.model.StayPoint> emitted = session.append(point, maxBufferPoints);
        int trimmed = Math.max(0, before + 1 - maxBufferPoints);
        if (trimmed > 0) {
            bufferTrims += trimmed;
            metrics.recordBufferTrim(trimmed);
        }
        return IngestResult.accepted(emitted);
    }

    @Override
    public IngestResult ingestBatch(String deviceId, List<GpsPoint> points, VehicleProfile profile) {
        if (points == null || points.isEmpty()) {
            return IngestResult.rejectedDuplicate();
        }
        List<GpsPoint> sorted = new ArrayList<>(points);
        sorted.sort(Comparator.comparing(GpsPoint::getThoiGian));
        List<com.example.gps.model.StayPoint> allEmitted = new ArrayList<>();
        boolean anyAccepted = false;
        for (GpsPoint point : sorted) {
            IngestResult r = ingest(deviceId, point, profile);
            if (r.accepted()) {
                anyAccepted = true;
                allEmitted.addAll(r.emittedStayPoints());
            }
        }
        if (!anyAccepted) {
            return IngestResult.rejectedDuplicate();
        }
        return IngestResult.accepted(allEmitted);
    }

    @Override
    public void clear(String deviceId) {
        String key = DeviceKeyResolver.normalize(deviceId);
        DeviceSessionState session = sessions.remove(key);
        seenEvents.remove(key);
        lastAccess.remove(key);
        if (session != null) {
            session.clear();
        }
    }

    @Override
    public List<String> activeDeviceIds() {
        evictExpiredSessions();
        return List.copyOf(sessions.keySet());
    }

    @Override
    public OnlineStayPointDetector newOnlineDetector(FrequentPlacesPipeline.Params params) {
        return new OnlineStayPointDetector(
                params.spDistMeters(),
                params.spTimeSeconds(),
                params.useSlidingCentroid());
    }

    @Override
    public SessionStoreStats stats() {
        return new SessionStoreStats(
                sessions.size(), duplicateIngests, bufferTrims, sessionEvictions);
    }

    private boolean isDuplicate(String deviceKey, GpsPoint point) {
        Set<IngestEventKey> seen = seenEvents.computeIfAbsent(deviceKey, k -> ConcurrentHashMap.newKeySet());
        return seen.contains(IngestEventKey.from(deviceKey, point));
    }

    private void markSeen(String deviceKey, GpsPoint point) {
        seenEvents.computeIfAbsent(deviceKey, k -> ConcurrentHashMap.newKeySet())
                .add(IngestEventKey.from(deviceKey, point));
    }

    private void evictExpiredSessions() {
        if (sessionTtl.isZero() || sessionTtl.isNegative()) {
            return;
        }
        Instant cutoff = Instant.now().minus(sessionTtl);
        for (Map.Entry<String, Instant> e : lastAccess.entrySet()) {
            if (e.getValue().isBefore(cutoff)) {
                String key = e.getKey();
                sessions.remove(key);
                seenEvents.remove(key);
                lastAccess.remove(key);
                sessionEvictions++;
                metrics.recordSessionEvicted();
            }
        }
    }
}

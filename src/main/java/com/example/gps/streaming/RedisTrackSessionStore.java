package com.example.gps.streaming;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.service.FrequentPlacesPipeline;

import java.util.List;
import java.util.Optional;

/**
 * Adapter Redis cho {@link TrackSessionStore}.
 *
 * <p>TODO: serialize {@link DeviceSessionState} buffer + dedup keys vao Redis.
 * Hien tai delegate sang in-memory de giu API on dinh.</p>
 */
public class RedisTrackSessionStore implements TrackSessionStore {

    private final InMemoryTrackSessionStore delegate;

    public RedisTrackSessionStore(InMemoryTrackSessionStore delegate) {
        this.delegate = delegate;
    }

    @Override
    public DeviceSessionState getOrCreate(String deviceId, VehicleProfile profile) {
        return delegate.getOrCreate(deviceId, profile);
    }

    @Override
    public Optional<DeviceSessionState> get(String deviceId) {
        return delegate.get(deviceId);
    }

    @Override
    public IngestResult ingest(String deviceId, GpsPoint point, VehicleProfile profile) {
        return delegate.ingest(deviceId, point, profile);
    }

    @Override
    public IngestResult ingestBatch(String deviceId, List<GpsPoint> points, VehicleProfile profile) {
        return delegate.ingestBatch(deviceId, points, profile);
    }

    @Override
    public void clear(String deviceId) {
        delegate.clear(deviceId);
    }

    @Override
    public List<String> activeDeviceIds() {
        return delegate.activeDeviceIds();
    }

    @Override
    public OnlineStayPointDetector newOnlineDetector(FrequentPlacesPipeline.Params params) {
        return delegate.newOnlineDetector(params);
    }

    @Override
    public SessionStoreStats stats() {
        return delegate.stats();
    }
}

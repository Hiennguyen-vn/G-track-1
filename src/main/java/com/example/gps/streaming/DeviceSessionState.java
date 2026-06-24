package com.example.gps.streaming;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.model.VehicleProfile;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Trang thai session cho mot device — buffer diem + stay points phat hien online.
 */
public class DeviceSessionState {

    private final String deviceId;
    private final VehicleProfile vehicleProfile;
    private final List<GpsPoint> buffer = new ArrayList<>();
    private final List<StayPoint> incrementalStayPoints = new ArrayList<>();
    private final OnlineStayPointDetector onlineDetector;

    private int totalIngested;
    private OffsetDateTime lastIngestTime;
    private int recomputeCount;

    public DeviceSessionState(String deviceId,
                              VehicleProfile vehicleProfile,
                              OnlineStayPointDetector onlineDetector) {
        this.deviceId = deviceId;
        this.vehicleProfile = vehicleProfile;
        this.onlineDetector = onlineDetector;
    }

    public synchronized List<StayPoint> append(GpsPoint point, int maxBufferPoints) {
        totalIngested++;
        lastIngestTime = point.getThoiGian();
        buffer.add(point);
        trimBuffer(maxBufferPoints);
        List<StayPoint> emitted = onlineDetector.onPoint(point);
        incrementalStayPoints.addAll(emitted);
        return List.copyOf(emitted);
    }

    public synchronized List<StayPoint> flushOnline() {
        List<StayPoint> emitted = onlineDetector.flush();
        incrementalStayPoints.addAll(emitted);
        return List.copyOf(emitted);
    }

    public synchronized void onRecomputed() {
        recomputeCount++;
    }

    private void trimBuffer(int maxBufferPoints) {
        if (maxBufferPoints <= 0) {
            return;
        }
        while (buffer.size() > maxBufferPoints) {
            buffer.remove(0);
        }
    }

    public String deviceId() {
        return deviceId;
    }

    public VehicleProfile vehicleProfile() {
        return vehicleProfile;
    }

    public synchronized List<GpsPoint> snapshotBuffer() {
        return List.copyOf(buffer);
    }

    public synchronized int bufferSize() {
        return buffer.size();
    }

    public synchronized int totalIngested() {
        return totalIngested;
    }

    public synchronized OffsetDateTime lastIngestTime() {
        return lastIngestTime;
    }

    public synchronized int incrementalStayPointCount() {
        return incrementalStayPoints.size();
    }

    public synchronized List<StayPoint> snapshotIncrementalStayPoints() {
        return List.copyOf(incrementalStayPoints);
    }

    public synchronized int recomputeCount() {
        return recomputeCount;
    }

    public synchronized int activeClusterSize() {
        return onlineDetector.activeClusterSize();
    }

    public synchronized boolean hasActiveCluster() {
        return onlineDetector.hasActiveCluster();
    }

    public synchronized void clear() {
        buffer.clear();
        incrementalStayPoints.clear();
        onlineDetector.flush();
        totalIngested = 0;
        lastIngestTime = null;
        recomputeCount = 0;
    }
}

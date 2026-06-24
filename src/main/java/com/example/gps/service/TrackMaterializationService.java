package com.example.gps.service;

import com.example.gps.infra.persistence.TrackPersistence;
import com.example.gps.model.GpsPoint;

import java.util.List;

/**
 * Luu raw track va ket qua pipeline vao persistence layer.
 */
public class TrackMaterializationService {

    private final TrackPersistence persistence;

    public TrackMaterializationService(TrackPersistence persistence) {
        this.persistence = persistence;
    }

    public boolean isPersistenceEnabled() {
        return persistence.isAvailable();
    }

    public void materialize(String deviceKey,
                            List<GpsPoint> rawPoints,
                            FrequentPlacesPipeline.Result result,
                            String vehicleProfile) {
        if (!persistence.isAvailable()) {
            return;
        }
        persistence.saveRawPoints(deviceKey, rawPoints);
        persistence.materializePipelineResult(deviceKey, result, vehicleProfile);
    }

    public void materializeAll(List<TrackAnalysisService.DeviceResult> results,
                               List<GpsPoint> allRawPoints,
                               String vehicleProfile) {
        if (!persistence.isAvailable()) {
            return;
        }
        for (TrackAnalysisService.DeviceResult deviceResult : results) {
            List<GpsPoint> devicePoints = allRawPoints.stream()
                    .filter(p -> deviceKeyMatches(p, deviceResult.deviceId()))
                    .toList();
            materialize(deviceResult.deviceId(), devicePoints, deviceResult.result(), vehicleProfile);
        }
    }

    private static boolean deviceKeyMatches(GpsPoint point, String deviceId) {
        String pointDevice = point.getMaDoiTuong();
        if (deviceId == null || "unknown".equals(deviceId)) {
            return pointDevice == null || pointDevice.isBlank();
        }
        return deviceId.equals(pointDevice);
    }
}

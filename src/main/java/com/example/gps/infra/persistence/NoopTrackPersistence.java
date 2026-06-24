package com.example.gps.infra.persistence;

import com.example.gps.model.GpsPoint;
import com.example.gps.service.FrequentPlacesPipeline;

import java.util.List;
import java.util.Optional;

/**
 * Persistence mac dinh khi chua bat DB — khong lam gi.
 */
public class NoopTrackPersistence implements TrackPersistence {

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public void saveRawPoints(String deviceKey, List<GpsPoint> rawPoints) {
    }

    @Override
    public long materializePipelineResult(String deviceKey,
                                          FrequentPlacesPipeline.Result result,
                                          String vehicleProfile) {
        return -1L;
    }

    @Override
    public List<StoredFrequentLocation> findLocationsByDevice(String deviceKey) {
        return List.of();
    }

    @Override
    public List<StoredFrequentLocation> findNearbyLocations(String deviceKey,
                                                            double lat,
                                                            double lon,
                                                            double radiusMeters) {
        return List.of();
    }

    @Override
    public List<StoredFrequentRoute> findRoutesByDevice(String deviceKey) {
        return List.of();
    }

    @Override
    public Optional<Long> latestRunId(String deviceKey) {
        return Optional.empty();
    }
}

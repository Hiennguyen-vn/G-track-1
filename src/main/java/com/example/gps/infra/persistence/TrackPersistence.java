package com.example.gps.infra.persistence;

import com.example.gps.model.GpsPoint;
import com.example.gps.service.FrequentPlacesPipeline;

import java.util.List;
import java.util.Optional;

/**
 * Luu va truy van ket qua pipeline / raw track.
 */
public interface TrackPersistence {

    boolean isAvailable();

    void saveRawPoints(String deviceKey, List<GpsPoint> rawPoints);

    /**
     * Luu ket qua pipeline — upsert locations/routes, ghi pipeline_runs.
     *
     * @return id cua pipeline run vua tao
     */
    long materializePipelineResult(String deviceKey,
                                 FrequentPlacesPipeline.Result result,
                                 String vehicleProfile);

    List<StoredFrequentLocation> findLocationsByDevice(String deviceKey);

    List<StoredFrequentLocation> findNearbyLocations(String deviceKey,
                                                     double lat,
                                                     double lon,
                                                     double radiusMeters);

    List<StoredFrequentRoute> findRoutesByDevice(String deviceKey);

    Optional<Long> latestRunId(String deviceKey);
}

package com.example.gps.api.dto;

import com.example.gps.infra.persistence.StoredFrequentRoute;

import java.util.List;

/**
 * DTO cho tuyen duong da luu trong DB.
 */
public record StoredRouteDto(
        long id,
        String deviceId,
        int fromClusterId,
        int toClusterId,
        double fromLat,
        double fromLon,
        double toLat,
        double toLon,
        int frequency,
        int totalPathPoints,
        List<double[]> path,
        boolean mapMatched,
        Double confidence,
        Double radioContinuityScore,
        String materializedAt) {

    public static StoredRouteDto from(StoredFrequentRoute route) {
        return new StoredRouteDto(
                route.id(),
                route.deviceKey(),
                route.fromClusterId(),
                route.toClusterId(),
                route.fromLat(),
                route.fromLon(),
                route.toLat(),
                route.toLon(),
                route.frequency(),
                route.totalPathPoints(),
                route.path(),
                route.mapMatched(),
                route.confidence(),
                route.radioContinuityScore(),
                route.materializedAt() == null ? null : route.materializedAt().toString());
    }
}

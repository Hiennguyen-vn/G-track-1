package com.example.gps.infra.persistence;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Ban ghi tuyen duong thuong xuyen da materialize trong DB.
 */
public record StoredFrequentRoute(
        long id,
        String deviceKey,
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
        OffsetDateTime materializedAt) {
}

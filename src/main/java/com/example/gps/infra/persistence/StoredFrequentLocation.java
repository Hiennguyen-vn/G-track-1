package com.example.gps.infra.persistence;

import java.time.OffsetDateTime;

/**
 * Ban ghi dia diem thuong den da materialize trong DB.
 */
public record StoredFrequentLocation(
        long id,
        String deviceKey,
        int clusterId,
        double lat,
        double lon,
        int visitCount,
        long totalDwellMinutes,
        OffsetDateTime firstSeen,
        OffsetDateTime lastSeen,
        String label,
        String dominantMaCell,
        String dominantTac,
        Double averageStayConfidence,
        Double signalQualityScore,
        Double distanceMeters) {
}

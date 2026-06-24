package com.example.gps.api.dto;

import com.example.gps.infra.persistence.StoredFrequentLocation;

/**
 * DTO cho dia diem da luu trong DB.
 */
public record StoredLocationDto(
        long id,
        String deviceId,
        int clusterId,
        double lat,
        double lon,
        int visitCount,
        long totalDwellMinutes,
        String firstSeen,
        String lastSeen,
        String label,
        String dominantMaCell,
        String dominantTac,
        Double averageStayConfidence,
        Double signalQualityScore,
        Double distanceMeters) {

    public static StoredLocationDto from(StoredFrequentLocation loc) {
        return new StoredLocationDto(
                loc.id(),
                loc.deviceKey(),
                loc.clusterId(),
                loc.lat(),
                loc.lon(),
                loc.visitCount(),
                loc.totalDwellMinutes(),
                loc.firstSeen() == null ? null : loc.firstSeen().toString(),
                loc.lastSeen() == null ? null : loc.lastSeen().toString(),
                loc.label(),
                loc.dominantMaCell(),
                loc.dominantTac(),
                loc.averageStayConfidence(),
                loc.signalQualityScore(),
                loc.distanceMeters());
    }
}

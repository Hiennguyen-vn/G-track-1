package com.example.gps.api.dto;

import com.example.gps.model.FrequentLocation;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Ban rut gon cua {@link FrequentLocation} de tra ve qua API (khong kem danh
 * sach diem dung thanh vien de JSON gon nhe).
 */
public record FrequentLocationDto(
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
        double averageStayConfidence,
        double signalQualityScore,
        List<String> topWifiMacs) {

    public static FrequentLocationDto from(FrequentLocation loc) {
        List<String> topMacs = (loc.getWifiFingerprint() != null && !loc.getWifiFingerprint().isEmpty())
                ? loc.getWifiFingerprint().topMacs(5)
                : Collections.emptyList();

        return new FrequentLocationDto(
                loc.getClusterId(),
                loc.getLat(),
                loc.getLon(),
                loc.getVisitCount(),
                loc.getTotalDwellMinutes(),
                loc.getFirstSeen(),
                loc.getLastSeen(),
                loc.getLabel(),
                loc.getDominantMaCell(),
                loc.getDominantTac(),
                loc.getAverageStayConfidence(),
                loc.getSignalQualityScore(),
                topMacs);
    }
}

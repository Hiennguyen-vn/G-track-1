package com.example.gps.api.dto;

import com.example.gps.model.StayPoint;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

/**
 * DTO cho stay point de expose confidence va chat luong tin hieu ra ngoai.
 */
public record StayPointDto(
        double lat,
        double lon,
        OffsetDateTime arrival,
        OffsetDateTime departure,
        int numPoints,
        long dwellMinutes,
        String dominantMaCell,
        String dominantTac,
        double confidence,
        double signalQualityScore,
        double dispersionMeters,
        List<String> topWifiMacs) {

    public static StayPointDto from(StayPoint sp) {
        List<String> topMacs = (sp.getWifiFingerprint() != null && !sp.getWifiFingerprint().isEmpty())
                ? sp.getWifiFingerprint().topMacs(5)
                : Collections.emptyList();
        return new StayPointDto(
                sp.getLat(),
                sp.getLon(),
                sp.getArrival(),
                sp.getDeparture(),
                sp.getNumPoints(),
                sp.getDwellMinutes(),
                sp.getDominantMaCell(),
                sp.getDominantTac(),
                sp.getConfidence(),
                sp.getSignalQualityScore(),
                sp.getDispersionMeters(),
                topMacs);
    }
}

package com.example.gps.api.dto;

import com.example.gps.model.StayPoint;
import com.example.gps.service.StreamingIngestService;

import java.util.List;

public record IngestResponse(
        String deviceId,
        boolean accepted,
        int bufferSize,
        int totalIngested,
        int newStayPoints,
        List<StayPointSummary> emittedStayPoints,
        String message) {

    public record StayPointSummary(
            double lat,
            double lon,
            String arrival,
            String departure,
            long dwellMinutes,
            int numPoints,
            String dominantMaCell,
            String dominantTac,
            double confidence,
            double signalQualityScore,
            double dispersionMeters,
            List<String> topWifiMacs) {

        public static StayPointSummary from(StayPoint sp) {
            return new StayPointSummary(
                    sp.getLat(),
                    sp.getLon(),
                    sp.getArrival().toString(),
                    sp.getDeparture().toString(),
                    sp.getDwellMinutes(),
                    sp.getNumPoints(),
                    sp.getDominantMaCell(),
                    sp.getDominantTac(),
                    sp.getConfidence(),
                    sp.getSignalQualityScore(),
                    sp.getDispersionMeters(),
                    sp.getWifiFingerprint() == null ? List.of() : sp.getWifiFingerprint().topMacs(5));
        }
    }

    public static IngestResponse from(StreamingIngestService.IngestResult result) {
        List<StayPointSummary> emitted = result.emittedStayPoints().stream()
                .map(StayPointSummary::from)
                .toList();
        return new IngestResponse(
                result.deviceId(),
                result.accepted(),
                result.bufferSize(),
                result.totalIngested(),
                result.newStayPoints(),
                emitted,
                result.message());
    }
}

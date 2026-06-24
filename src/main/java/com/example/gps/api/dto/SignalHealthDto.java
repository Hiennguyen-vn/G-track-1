package com.example.gps.api.dto;

import com.example.gps.service.SignalHealthAnalyzer;

/**
 * DTO tong hop chat luong tin hieu theo device.
 */
public record SignalHealthDto(
        String deviceId,
        double wifiCoverageRatio,
        double cellCoverageRatio,
        double tacCoverageRatio,
        int uniqueCellCount,
        int uniqueTacCount,
        String dominantMaCell,
        String dominantTac,
        double averageStayConfidence,
        double averageSignalQualityScore,
        double radioStabilityScore) {

    public static SignalHealthDto from(String deviceId, SignalHealthAnalyzer.Summary summary) {
        if (summary == null) {
            return new SignalHealthDto(deviceId, 0.0, 0.0, 0.0, 0, 0, null, null, 0.0, 0.0, 0.0);
        }
        return new SignalHealthDto(
                deviceId,
                summary.wifiCoverageRatio(),
                summary.cellCoverageRatio(),
                summary.tacCoverageRatio(),
                summary.uniqueCellCount(),
                summary.uniqueTacCount(),
                summary.dominantMaCell(),
                summary.dominantTac(),
                summary.averageStayConfidence(),
                summary.averageSignalQualityScore(),
                summary.radioStabilityScore());
    }
}

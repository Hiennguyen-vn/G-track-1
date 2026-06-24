package com.example.gps.service;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tong hop cac chi so "signal health" de quan sat chat luong GPS/WiFi/Cell/TAC theo device.
 */
public final class SignalHealthAnalyzer {

    private SignalHealthAnalyzer() {
    }

    public record Summary(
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
    }

    public static Summary analyze(List<GpsPoint> points, List<StayPoint> stayPoints) {
        List<GpsPoint> safePoints = points == null ? List.of() : points;
        List<StayPoint> safeStays = stayPoints == null ? List.of() : stayPoints;
        if (safePoints.isEmpty() && safeStays.isEmpty()) {
            return new Summary(0.0, 0.0, 0.0, 0, 0, null, null, 0.0, 0.0, 0.0);
        }

        int totalPoints = Math.max(1, safePoints.size());
        int wifiCount = 0;
        int cellCount = 0;
        int tacCount = 0;
        Map<String, Integer> cellFreq = new HashMap<>();
        Map<String, Integer> tacFreq = new HashMap<>();

        for (GpsPoint point : safePoints) {
            if (point.getDuLieuWifi() != null && !point.getDuLieuWifi().isBlank()) {
                wifiCount++;
            }
            String cell = normalize(point.getMaCell());
            if (cell != null) {
                cellCount++;
                cellFreq.put(cell, cellFreq.getOrDefault(cell, 0) + 1);
            }
            String tac = normalize(point.getTac());
            if (tac != null) {
                tacCount++;
                tacFreq.put(tac, tacFreq.getOrDefault(tac, 0) + 1);
            }
        }

        double avgStayConfidence = 0.0;
        double avgSignalQuality = 0.0;
        if (!safeStays.isEmpty()) {
            for (StayPoint sp : safeStays) {
                avgStayConfidence += sp.getConfidence();
                avgSignalQuality += sp.getSignalQualityScore();
            }
            avgStayConfidence /= safeStays.size();
            avgSignalQuality /= safeStays.size();
        }

        String dominantCell = dominantKey(cellFreq);
        String dominantTac = dominantKey(tacFreq);
        double cellDominance = dominanceRatio(cellFreq, cellCount);
        double tacDominance = dominanceRatio(tacFreq, tacCount);
        double radioStability = clamp01(0.5 * cellDominance + 0.5 * tacDominance);

        return new Summary(
                (double) wifiCount / totalPoints,
                (double) cellCount / totalPoints,
                (double) tacCount / totalPoints,
                cellFreq.size(),
                tacFreq.size(),
                dominantCell,
                dominantTac,
                avgStayConfidence,
                avgSignalQuality,
                radioStability);
    }

    private static String dominantKey(Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    private static double dominanceRatio(Map<String, Integer> counts, int total) {
        if (counts.isEmpty() || total <= 0) {
            return 0.0;
        }
        int dominant = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        return (double) dominant / total;
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase();
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}

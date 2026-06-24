package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.WifiFingerprint;
import com.example.gps.util.GeoUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tinh diem tin cay [0,1] cho stay point dua tren duration, dispersion, HDOP, WiFi/cell.
 */
public final class StayPointConfidenceCalculator {

    private StayPointConfidenceCalculator() {
    }

    public record ConfidenceResult(double confidence, double signalQualityScore, double dispersionMeters) {
    }

    /**
     * @param points      cac diem GPS trong cum stay
     * @param durationSec thoi gian dung (giay)
     * @param minDurationSec nguong thoi gian toi thieu cua detector
     * @param wifi        fingerprint (co the null)
     * @param dominantCell MaCell dominant (co the null)
     * @param dominantTac TAC dominant (co the null)
     */
    public static ConfidenceResult compute(List<GpsPoint> points,
                                           long durationSec,
                                           long minDurationSec,
                                           WifiFingerprint wifi,
                                           String dominantCell,
                                           String dominantTac) {
        if (points == null || points.isEmpty()) {
            return new ConfidenceResult(0.0, 0.0, 0.0);
        }

        double[] centroid = centroid(points);
        double dispersion = maxDistanceFromCentroid(points, centroid[0], centroid[1]);
        double durationScore = Math.min(1.0, (double) durationSec / Math.max(1, minDurationSec * 2));
        double dispersionScore = Math.max(0.0, 1.0 - dispersion / 80.0);
        double hdopScore = meanHdopScore(points);
        double sensorScore = sensorConsistencyScore(points, wifi, dominantCell, dominantTac);

        double confidence = 0.30 * durationScore
                + 0.25 * dispersionScore
                + 0.20 * hdopScore
                + 0.25 * sensorScore;
        return new ConfidenceResult(clamp(confidence), clamp(sensorScore), dispersion);
    }

    private static double[] centroid(List<GpsPoint> points) {
        double sumLat = 0, sumLon = 0;
        int n = 0;
        for (GpsPoint p : points) {
            sumLat += p.getViDo();
            sumLon += p.getKinhDo();
            n++;
        }
        return new double[]{sumLat / n, sumLon / n};
    }

    private static double maxDistanceFromCentroid(List<GpsPoint> points, double lat, double lon) {
        double max = 0.0;
        for (GpsPoint p : points) {
            max = Math.max(max, GeoUtils.haversine(lat, lon, p.getViDo(), p.getKinhDo()));
        }
        return max;
    }

    private static double meanHdopScore(List<GpsPoint> points) {
        double sum = 0;
        int count = 0;
        for (GpsPoint p : points) {
            if (p.getHdop() != null && p.getHdop() > 0) {
                sum += Math.max(0.0, 1.0 - p.getHdop() / 10.0);
                count++;
            }
        }
        return count == 0 ? 0.5 : sum / count;
    }

    private static double sensorConsistencyScore(List<GpsPoint> points,
                                                 WifiFingerprint wifi,
                                                 String dominantCell,
                                                 String dominantTac) {
        double score = 0.0;
        int factors = 0;

        if (wifi != null && !wifi.isEmpty()) {
            score += wifiStrengthScore(wifi) * 0.35 + wifiScanStability(points) * 0.65;
            factors++;
        }
        if (dominantCell != null && !dominantCell.isBlank()) {
            score += dominantRatio(points, dominantCell, GpsPoint::getMaCell);
            factors++;
        }
        if (dominantTac != null && !dominantTac.isBlank()) {
            score += dominantRatio(points, dominantTac, GpsPoint::getTac);
            factors++;
        }

        if (factors == 0) {
            return 0.4;
        }
        return score / factors;
    }

    private static double wifiStrengthScore(WifiFingerprint wifi) {
        return Math.min(1.0, wifi.size() / 5.0);
    }

    private static double wifiScanStability(List<GpsPoint> points) {
        WifiFingerprint prev = null;
        double sum = 0.0;
        int pairs = 0;
        for (GpsPoint p : points) {
            WifiFingerprint current = fingerprintOf(p);
            if (current == null || current.isEmpty()) {
                continue;
            }
            if (prev != null) {
                sum += prev.similarity(current);
                pairs++;
            }
            prev = current;
        }
        return pairs == 0 ? 0.5 : clamp(sum / pairs);
    }

    private static double dominantRatio(List<GpsPoint> points,
                                        String dominantValue,
                                        java.util.function.Function<GpsPoint, String> extractor) {
        Map<String, Integer> counts = new HashMap<>();
        for (GpsPoint p : points) {
            String value = normalizeSignal(extractor.apply(p));
            if (value != null) {
                counts.put(value, counts.getOrDefault(value, 0) + 1);
            }
        }
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0) {
            return 0.5;
        }
        return (double) counts.getOrDefault(normalizeSignal(dominantValue), 0) / total;
    }

    private static WifiFingerprint fingerprintOf(GpsPoint point) {
        if (point == null || point.getDuLieuWifi() == null || point.getDuLieuWifi().isBlank()) {
            return null;
        }
        var entries = WifiParser.parse(point.getDuLieuWifi());
        if (entries.isEmpty()) {
            return null;
        }
        return new WifiFingerprint.Builder().addScan(entries).build();
    }

    private static String normalizeSignal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase();
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}

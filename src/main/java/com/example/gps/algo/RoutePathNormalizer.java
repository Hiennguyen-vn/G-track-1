package com.example.gps.algo;

import com.example.gps.util.GeoUtils;

import java.util.ArrayList;
import java.util.List;

/** Chuan hoa polyline route: loai trung, waypoint loi, downsample on dinh. */
public final class RoutePathNormalizer {

    private static final double MIN_SEGMENT_METERS = 3.0;

    private RoutePathNormalizer() {
    }

    public static List<double[]> normalize(List<double[]> path, int maxWaypoints) {
        if (path == null || path.isEmpty()) {
            return List.of();
        }
        List<double[]> deduped = deduplicate(path);
        return downsampleStable(deduped, maxWaypoints);
    }

    public static double estimateConfidence(List<double[]> path, boolean mapMatched, int frequency) {
        return estimateConfidence(path, mapMatched, frequency, 0.5);
    }

    public static double estimateConfidence(List<double[]> path,
                                            boolean mapMatched,
                                            int frequency,
                                            double radioContinuityScore) {
        if (path == null || path.isEmpty()) {
            return 0.0;
        }
        double pointScore = Math.min(1.0, path.size() / 50.0);
        double freqScore = Math.min(1.0, frequency / 5.0);
        double matchBonus = mapMatched ? 0.2 : 0.0;
        double radioScore = Math.max(0.0, Math.min(1.0, radioContinuityScore));
        return Math.min(1.0, 0.30 * pointScore + 0.30 * freqScore + 0.20 * radioScore + 0.20 + matchBonus);
    }

    private static List<double[]> deduplicate(List<double[]> path) {
        List<double[]> result = new ArrayList<>();
        double[] prev = null;
        for (double[] wp : path) {
            if (wp == null || wp.length < 2 || !isValid(wp[0], wp[1])) {
                continue;
            }
            if (prev != null) {
                double d = GeoUtils.haversine(prev[0], prev[1], wp[0], wp[1]);
                if (d < MIN_SEGMENT_METERS) {
                    continue;
                }
            }
            result.add(new double[]{wp[0], wp[1]});
            prev = wp;
        }
        return result;
    }

    private static boolean isValid(double lat, double lon) {
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    private static List<double[]> downsampleStable(List<double[]> path, int maxPts) {
        if (path.size() <= maxPts) {
            return path;
        }
        List<double[]> result = new ArrayList<>(maxPts);
        double step = (double) (path.size() - 1) / (maxPts - 1);
        for (int i = 0; i < maxPts; i++) {
            int idx = (int) Math.round(i * step);
            result.add(path.get(Math.min(idx, path.size() - 1)));
        }
        return result;
    }
}

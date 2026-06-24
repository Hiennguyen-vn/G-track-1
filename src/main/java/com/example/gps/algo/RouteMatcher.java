package com.example.gps.algo;

import java.util.List;

/**
 * Abstraction map-matching — tich hop GraphHopper/Valhalla sau ma khong doi pipeline.
 */
public interface RouteMatcher {

    MatchResult match(List<double[]> rawPath, MatchContext context);

    record MatchContext(double fromLat, double fromLon, double toLat, double toLon) {
    }

    record MatchResult(List<double[]> path, boolean mapMatched, double confidence) {
        public static MatchResult passthrough(List<double[]> path, double confidence) {
            return new MatchResult(path, false, confidence);
        }
    }
}

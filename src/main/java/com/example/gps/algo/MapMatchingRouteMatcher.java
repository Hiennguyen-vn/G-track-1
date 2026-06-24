package com.example.gps.algo;

import java.util.List;

/**
 * Placeholder adapter cho GraphHopper / Valhalla map matching.
 *
 * <p>TODO: goi REST API hoac native client khi co endpoint. Hien tai tra ve path
 * da chuan hoa + {@code mapMatched=false}.</p>
 */
public class MapMatchingRouteMatcher implements RouteMatcher {

    private final String endpointUrl;
    private final RouteMatcher fallback;

    public MapMatchingRouteMatcher(String endpointUrl) {
        this(endpointUrl, new NoopRouteMatcher());
    }

    public MapMatchingRouteMatcher(String endpointUrl, RouteMatcher fallback) {
        this.endpointUrl = endpointUrl;
        this.fallback = fallback;
    }

    @Override
    public MatchResult match(List<double[]> rawPath, MatchContext context) {
        if (endpointUrl == null || endpointUrl.isBlank()) {
            return fallback.match(rawPath, context);
        }
        // TODO: HTTP call to map-matching service
        List<double[]> normalized = RoutePathNormalizer.normalize(rawPath, 200);
        double confidence = RoutePathNormalizer.estimateConfidence(normalized, false, 1);
        return MatchResult.passthrough(normalized, confidence);
    }
}

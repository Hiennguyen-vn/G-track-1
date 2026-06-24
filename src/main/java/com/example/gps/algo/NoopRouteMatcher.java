package com.example.gps.algo;

import java.util.List;

/** Giữ nguyên path GPS — chưa snap vào đường. */
public class NoopRouteMatcher implements RouteMatcher {

    @Override
    public MatchResult match(List<double[]> rawPath, MatchContext context) {
        double confidence = RoutePathNormalizer.estimateConfidence(rawPath, false, 1);
        return MatchResult.passthrough(rawPath, confidence);
    }
}

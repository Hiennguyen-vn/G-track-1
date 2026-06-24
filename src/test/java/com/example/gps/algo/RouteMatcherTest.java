package com.example.gps.algo;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteMatcherTest {

    @Test
    void noopMatcher_keepsPathUnmatched() {
        RouteMatcher matcher = new NoopRouteMatcher();
        List<double[]> path = List.of(
                new double[]{21.0, 105.0},
                new double[]{21.01, 105.01},
                new double[]{21.02, 105.02}
        );
        RouteMatcher.MatchResult result = matcher.match(
                path, new RouteMatcher.MatchContext(21.0, 105.0, 21.02, 105.02));
        assertFalse(result.mapMatched());
        assertTrue(result.confidence() > 0);
    }

    @Test
    void pathNormalizer_deduplicatesClosePoints() {
        List<double[]> path = List.of(
                new double[]{21.0, 105.0},
                new double[]{21.000001, 105.000001},
                new double[]{21.01, 105.01}
        );
        List<double[]> normalized = RoutePathNormalizer.normalize(path, 200);
        assertTrue(normalized.size() <= 2);
    }
}

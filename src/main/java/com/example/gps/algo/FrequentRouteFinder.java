package com.example.gps.algo;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.FrequentRoute;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Phat hien cac tuyen duong di chuyen thuong xuyen tu du lieu GPS da xu ly.
 */
public class FrequentRouteFinder {

    private final RouteMatcher routeMatcher;
    private final int maxWaypoints;

    public FrequentRouteFinder() {
        this(new NoopRouteMatcher(), AlgorithmTuning.defaults());
    }

    public FrequentRouteFinder(RouteMatcher routeMatcher, AlgorithmTuning tuning) {
        this.routeMatcher = routeMatcher;
        this.maxWaypoints = tuning.maxRouteWaypoints();
    }

    public List<FrequentRoute> find(List<GpsPoint> smoothedPoints,
                                    List<StayPoint> stayPoints,
                                    List<FrequentLocation> locations) {

        if (stayPoints == null || stayPoints.size() < 2 || locations == null || locations.isEmpty()) {
            return List.of();
        }

        Map<Instant, Integer> spClusterMap = buildStayPointClusterMap(stayPoints, locations);

        List<GpsPoint> sortedPoints = new ArrayList<>(smoothedPoints);
        sortedPoints.sort(Comparator.comparing(GpsPoint::getThoiGian));

        Map<RouteKey, List<List<double[]>>> routeSegmentsMap = new HashMap<>();

        List<StayPoint> sortedStayPoints = new ArrayList<>(stayPoints);
        sortedStayPoints.sort(Comparator.comparing(StayPoint::getArrival));

        for (int i = 0; i < sortedStayPoints.size() - 1; i++) {
            StayPoint from = sortedStayPoints.get(i);
            StayPoint to   = sortedStayPoints.get(i + 1);

            Integer fromCluster = spClusterMap.get(from.getArrival().toInstant());
            Integer toCluster   = spClusterMap.get(to.getArrival().toInstant());

            if (fromCluster == null || toCluster == null || fromCluster.equals(toCluster)) {
                continue;
            }

            RouteKey key = new RouteKey(fromCluster, toCluster);

            List<double[]> segment = extractSegment(sortedPoints,
                    from.getDeparture(), to.getArrival());

            if (segment.isEmpty()) {
                segment = new ArrayList<>();
                segment.add(new double[]{from.getLat(), from.getLon()});
                segment.add(new double[]{to.getLat(), to.getLon()});
            }

            routeSegmentsMap
                    .computeIfAbsent(key, k -> new ArrayList<>())
                    .add(segment);
        }

        List<FrequentRoute> routes = new ArrayList<>();

        Map<Integer, FrequentLocation> locMap = new HashMap<>();
        for (FrequentLocation loc : locations) {
            locMap.put(loc.getClusterId(), loc);
        }

        for (Map.Entry<RouteKey, List<List<double[]>>> entry : routeSegmentsMap.entrySet()) {
            RouteKey key      = entry.getKey();
            List<List<double[]>> segments = entry.getValue();

            FrequentLocation fromLoc = locMap.get(key.fromCluster);
            FrequentLocation toLoc   = locMap.get(key.toCluster);
            if (fromLoc == null || toLoc == null) continue;

            int frequency = segments.size();

            List<List<double[]>> sortedByLen = new ArrayList<>(segments);
            sortedByLen.sort(Comparator.comparingInt(List::size));
            List<double[]> bestPath = sortedByLen.get(sortedByLen.size() / 2);

            int totalPathPoints = segments.stream().mapToInt(List::size).sum();

            List<double[]> normalized = RoutePathNormalizer.normalize(bestPath, maxWaypoints);
            RouteMatcher.MatchResult matched = routeMatcher.match(
                    normalized,
                    new RouteMatcher.MatchContext(
                            fromLoc.getLat(), fromLoc.getLon(),
                            toLoc.getLat(), toLoc.getLon()));
            double radioContinuity = estimateRadioContinuity(fromLoc, toLoc);
            double confidence = RoutePathNormalizer.estimateConfidence(
                    matched.path(), matched.mapMatched(), frequency, radioContinuity);

            routes.add(new FrequentRoute(
                    key.fromCluster, key.toCluster,
                    fromLoc.getLat(), fromLoc.getLon(),
                    toLoc.getLat(), toLoc.getLon(),
                    frequency,
                    matched.path(),
                    totalPathPoints,
                    matched.mapMatched(),
                    confidence,
                    radioContinuity
            ));
        }

        routes.sort(Comparator.comparingInt(FrequentRoute::getFrequency).reversed());
        return routes;
    }

    private Map<Instant, Integer> buildStayPointClusterMap(
            List<StayPoint> stayPoints, List<FrequentLocation> locations) {

        Map<Instant, Integer> map = new HashMap<>();

        for (FrequentLocation loc : locations) {
            if (loc.getMembers() == null) continue;
            for (StayPoint member : loc.getMembers()) {
                map.put(member.getArrival().toInstant(), loc.getClusterId());
            }
        }
        return map;
    }

    private List<double[]> extractSegment(List<GpsPoint> sortedPoints,
                                           OffsetDateTime fromTime,
                                           OffsetDateTime toTime) {
        List<double[]> segment = new ArrayList<>();
        if (fromTime == null || toTime == null || fromTime.isAfter(toTime)) {
            return segment;
        }

        Instant from = fromTime.toInstant();
        Instant to   = toTime.toInstant();

        int lo = lowerBound(sortedPoints, from);

        for (int i = lo; i < sortedPoints.size(); i++) {
            GpsPoint p = sortedPoints.get(i);
            if (p.getThoiGian() == null) continue;
            Instant t = p.getThoiGian().toInstant();
            if (t.isAfter(to)) break;
            segment.add(new double[]{p.getViDo(), p.getKinhDo()});
        }
        return segment;
    }

    private int lowerBound(List<GpsPoint> sortedPoints, Instant target) {
        int lo = 0;
        int hi = sortedPoints.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            GpsPoint p = sortedPoints.get(mid);
            Instant t  = p.getThoiGian() != null ? p.getThoiGian().toInstant() : Instant.MAX;
            if (t.isBefore(target)) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private static double estimateRadioContinuity(FrequentLocation fromLoc, FrequentLocation toLoc) {
        double score = 0.0;
        int factors = 0;
        if (fromLoc.getDominantMaCell() != null && toLoc.getDominantMaCell() != null) {
            score += fromLoc.getDominantMaCell().equals(toLoc.getDominantMaCell()) ? 1.0 : 0.35;
            factors++;
        }
        if (fromLoc.getDominantTac() != null && toLoc.getDominantTac() != null) {
            score += fromLoc.getDominantTac().equals(toLoc.getDominantTac()) ? 1.0 : 0.45;
            factors++;
        }
        return factors == 0 ? 0.5 : score / factors;
    }

    private static final class RouteKey {
        final int fromCluster;
        final int toCluster;

        RouteKey(int fromCluster, int toCluster) {
            this.fromCluster = fromCluster;
            this.toCluster   = toCluster;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof RouteKey)) return false;
            RouteKey r = (RouteKey) o;
            return fromCluster == r.fromCluster && toCluster == r.toCluster;
        }

        @Override
        public int hashCode() {
            return Objects.hash(fromCluster, toCluster);
        }
    }
}

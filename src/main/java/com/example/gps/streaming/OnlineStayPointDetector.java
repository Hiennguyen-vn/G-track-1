package com.example.gps.streaming;

import com.example.gps.algo.StayPointConfidenceCalculator;
import com.example.gps.algo.WifiParser;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.model.WifiFingerprint;
import com.example.gps.model.WifiScanEntry;
import com.example.gps.util.GeoUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Phat hien stay point theo thoi gian thuc — phien ban online cua Li et al.
 *
 * <p>Phat ra stay point ngay khi thiet bi roi khoi cum (diem moi vuot ban kinh),
 * khong can cho toan bo batch.</p>
 */
public class OnlineStayPointDetector {
    private static final double WIFI_CONTINUITY_THRESHOLD = 0.75;
    private static final double TAC_GRACE_DISTANCE_MULTIPLIER = 1.35;

    private final double distThresholdMeters;
    private final long timeThresholdSeconds;
    private final boolean useSlidingCentroid;

    private ActiveCluster active;

    public OnlineStayPointDetector(double distThresholdMeters,
                                   long timeThresholdSeconds,
                                   boolean useSlidingCentroid) {
        this.distThresholdMeters = distThresholdMeters;
        this.timeThresholdSeconds = timeThresholdSeconds;
        this.useSlidingCentroid = useSlidingCentroid;
    }

    /**
     * Xu ly mot diem moi, co the phat ra stay point neu cum truoc do ket thuc.
     */
    public List<StayPoint> onPoint(GpsPoint point) {
        List<StayPoint> emitted = new ArrayList<>();
        if (point == null || point.getThoiGian() == null) {
            return emitted;
        }

        if (active == null) {
            active = ActiveCluster.start(point);
            return emitted;
        }

        double dist = GeoUtils.haversine(
                active.anchorLat, active.anchorLon, point.getViDo(), point.getKinhDo());

        if (shouldKeepInActiveCluster(point, dist)) {
            active.points.add(point);
            active.observe(point);
            if (useSlidingCentroid) {
                active.updateCentroid();
            }
        } else {
            emitted.addAll(closeActiveIfValid());
            active = ActiveCluster.start(point);
        }
        return emitted;
    }

    /** Dong cum hien tai neu du dieu kien (goi khi flush session). */
    public List<StayPoint> flush() {
        List<StayPoint> emitted = closeActiveIfValid();
        active = null;
        return emitted;
    }

    public boolean hasActiveCluster() {
        return active != null;
    }

    public int activeClusterSize() {
        return active == null ? 0 : active.points.size();
    }

    private List<StayPoint> closeActiveIfValid() {
        List<StayPoint> emitted = new ArrayList<>();
        if (active == null || active.points.size() < 2) {
            active = null;
            return emitted;
        }

        OffsetDateTime arrival = active.points.get(0).getThoiGian();
        OffsetDateTime departure = active.points.get(active.points.size() - 1).getThoiGian();
        long durationSec = Duration.between(arrival, departure).getSeconds();

        if (durationSec >= timeThresholdSeconds) {
            emitted.add(buildStayPoint(active.points, arrival, departure));
        }
        active = null;
        return emitted;
    }

    private static StayPoint buildStayPoint(List<GpsPoint> points,
                                            OffsetDateTime arrival,
                                            OffsetDateTime departure) {
        double sumLat = 0;
        double sumLon = 0;
        WifiFingerprint.Builder wifiBuilder = new WifiFingerprint.Builder();
        Map<String, Integer> cellCounts = new HashMap<>();
        Map<String, Integer> tacCounts = new HashMap<>();

        for (GpsPoint p : points) {
            sumLat += p.getViDo();
            sumLon += p.getKinhDo();
            if (p.getDuLieuWifi() != null && !p.getDuLieuWifi().isBlank()) {
                List<WifiScanEntry> entries = WifiParser.parse(p.getDuLieuWifi());
                wifiBuilder.addScan(entries);
            }
            if (p.getMaCell() != null && !p.getMaCell().isBlank()) {
                cellCounts.put(p.getMaCell(), cellCounts.getOrDefault(p.getMaCell(), 0) + 1);
            }
            if (p.getTac() != null && !p.getTac().isBlank()) {
                tacCounts.put(p.getTac(), tacCounts.getOrDefault(p.getTac(), 0) + 1);
            }
        }

        WifiFingerprint fingerprint = wifiBuilder.hasData() ? wifiBuilder.build() : null;
        String dominantCell = cellCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
        String dominantTac = tacCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
        long durationSec = Duration.between(arrival, departure).getSeconds();
        var conf = StayPointConfidenceCalculator.compute(
                points, durationSec, Math.max(1L, durationSec), fingerprint, dominantCell, dominantTac);

        return new StayPoint(
                sumLat / points.size(),
                sumLon / points.size(),
                arrival,
                departure,
                points.size(),
                fingerprint,
                dominantCell,
                dominantTac,
                conf.confidence(),
                conf.signalQualityScore(),
                conf.dispersionMeters());
    }

    private boolean shouldKeepInActiveCluster(GpsPoint point, double distMeters) {
        if (distMeters <= distThresholdMeters) {
            return true;
        }
        if (active == null) {
            return false;
        }

        String pointCell = normalize(point.getMaCell());
        String pointTac = normalize(point.getTac());
        WifiFingerprint currentWifi = wifiFingerprintOf(point);

        boolean sameCell = pointCell != null && pointCell.equals(active.dominantCell());
        boolean sameTac = pointTac != null && pointTac.equals(active.dominantTac());
        boolean wifiContinuous = currentWifi != null
                && active.wifiFingerprint() != null
                && active.wifiFingerprint().similarity(currentWifi) >= WIFI_CONTINUITY_THRESHOLD;

        if (sameCell || wifiContinuous) {
            return true;
        }
        return sameTac && distMeters <= distThresholdMeters * TAC_GRACE_DISTANCE_MULTIPLIER;
    }

    private static WifiFingerprint wifiFingerprintOf(GpsPoint point) {
        if (point == null || point.getDuLieuWifi() == null || point.getDuLieuWifi().isBlank()) {
            return null;
        }
        List<WifiScanEntry> entries = WifiParser.parse(point.getDuLieuWifi());
        if (entries.isEmpty()) {
            return null;
        }
        return new WifiFingerprint.Builder().addScan(entries).build();
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase();
    }

    private static final class ActiveCluster {
        private final List<GpsPoint> points = new ArrayList<>();
        private final Map<String, Integer> cellCounts = new HashMap<>();
        private final Map<String, Integer> tacCounts = new HashMap<>();
        private WifiFingerprint wifiFingerprint;
        private double anchorLat;
        private double anchorLon;

        static ActiveCluster start(GpsPoint first) {
            ActiveCluster cluster = new ActiveCluster();
            cluster.points.add(first);
            cluster.anchorLat = first.getViDo();
            cluster.anchorLon = first.getKinhDo();
            cluster.observe(first);
            return cluster;
        }

        void observe(GpsPoint point) {
            String cell = normalize(point.getMaCell());
            if (cell != null) {
                cellCounts.put(cell, cellCounts.getOrDefault(cell, 0) + 1);
            }
            String tac = normalize(point.getTac());
            if (tac != null) {
                tacCounts.put(tac, tacCounts.getOrDefault(tac, 0) + 1);
            }
            WifiFingerprint pointWifi = wifiFingerprintOf(point);
            if (pointWifi != null && !pointWifi.isEmpty()) {
                wifiFingerprint = WifiFingerprint.merge(wifiFingerprint, pointWifi);
            }
        }

        String dominantCell() {
            return dominant(cellCounts);
        }

        String dominantTac() {
            return dominant(tacCounts);
        }

        WifiFingerprint wifiFingerprint() {
            return wifiFingerprint;
        }

        void updateCentroid() {
            double sumLat = 0;
            double sumLon = 0;
            for (GpsPoint p : points) {
                sumLat += p.getViDo();
                sumLon += p.getKinhDo();
            }
            anchorLat = sumLat / points.size();
            anchorLon = sumLon / points.size();
        }

        private static String dominant(Map<String, Integer> counts) {
            return counts.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse(null);
        }
    }
}

package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Loc outlier theo toc do, gia toc va heading — buoc lam sach "Tang 1".
 *
 * <p>Giữ logic max speed anchor-based. Bo sung:</p>
 * <ul>
 *   <li>Kiem tra gia toc bat thuong</li>
 *   <li>Kiem tra thay doi heading khi co du diem va toc do du lon</li>
 *   <li>Xu ly an toan dt &le; 0, duplicate timestamp, toa do thieu/loi</li>
 * </ul>
 */
public class SpeedOutlierFilter {

    private final double maxSpeedMps;
    private final double maxAccelerationMps2;
    private final double maxHeadingChangeDegPerSec;

    private int removedCount = 0;

    public SpeedOutlierFilter(double maxSpeedMps) {
        this(maxSpeedMps, AlgorithmTuning.defaults());
    }

    public SpeedOutlierFilter(double maxSpeedMps, AlgorithmTuning tuning) {
        this.maxSpeedMps = maxSpeedMps;
        this.maxAccelerationMps2 = tuning.maxAccelerationMps2();
        this.maxHeadingChangeDegPerSec = tuning.maxHeadingChangeDegPerSec();
    }

    public int getRemovedCount() {
        return removedCount;
    }

    public List<GpsPoint> filter(List<GpsPoint> input) {
        removedCount = 0;
        List<GpsPoint> result = new ArrayList<>();
        if (input == null || input.isEmpty()) {
            return result;
        }

        List<GpsPoint> pts = new ArrayList<>(input);
        pts.sort(Comparator.comparing(GpsPoint::getThoiGian, Comparator.nullsLast(Comparator.naturalOrder())));

        List<GpsPoint> valid = new ArrayList<>();
        for (GpsPoint p : pts) {
            if (hasValidCoordinates(p) && p.getThoiGian() != null) {
                valid.add(p);
            } else {
                removedCount++;
            }
        }
        if (valid.isEmpty()) {
            return result;
        }

        int initWindow = Math.min(5, valid.size());
        GpsPoint anchor = selectInitialAnchor(valid.subList(0, initWindow));
        result.add(anchor);

        int anchorIdx = valid.indexOf(anchor);
        GpsPoint prevForHeading = anchor;
        double prevSpeed = 0.0;

        for (int i = anchorIdx - 1; i >= 0; i--) {
            GpsPoint p = valid.get(i);
            if (!isKinematicallyValid(anchor, p, prevSpeed)) {
                removedCount++;
                continue;
            }
            result.add(0, p);
            prevSpeed = speedBetween(p, anchor);
            anchor = p;
        }

        anchor = result.get(result.size() - 1);
        anchorIdx = valid.indexOf(anchor);
        prevForHeading = anchor;
        prevSpeed = result.size() >= 2
                ? speedBetween(result.get(result.size() - 2), anchor)
                : 0.0;

        for (int i = anchorIdx + 1; i < valid.size(); i++) {
            GpsPoint p = valid.get(i);
            if (!isKinematicallyValid(anchor, p, prevSpeed)) {
                removedCount++;
                continue;
            }
            if (!isHeadingConsistent(prevForHeading, anchor, p)) {
                removedCount++;
                continue;
            }
            result.add(p);
            prevSpeed = speedBetween(anchor, p);
            prevForHeading = anchor;
            anchor = p;
        }
        return result;
    }

    private boolean isKinematicallyValid(GpsPoint anchor, GpsPoint candidate, double prevSpeed) {
        double dt = secondsBetween(anchor.getThoiGian(), candidate.getThoiGian());
        if (dt <= 0) {
            return false;
        }
        double speed = GeoUtils.haversine(
                anchor.getViDo(), anchor.getKinhDo(),
                candidate.getViDo(), candidate.getKinhDo()) / dt;
        if (speed > maxSpeedMps) {
            return false;
        }
        double accel = Math.abs(speed - prevSpeed) / dt;
        return accel <= maxAccelerationMps2;
    }

    private boolean isHeadingConsistent(GpsPoint prev, GpsPoint anchor, GpsPoint candidate) {
        double dt = secondsBetween(anchor.getThoiGian(), candidate.getThoiGian());
        if (dt <= 0 || prev == null) {
            return true;
        }
        double speed = GeoUtils.haversine(
                anchor.getViDo(), anchor.getKinhDo(),
                candidate.getViDo(), candidate.getKinhDo()) / dt;
        if (speed < 1.0) {
            return true;
        }
        double h1 = bearing(prev, anchor);
        double h2 = bearing(anchor, candidate);
        double delta = Math.abs(normalizeAngle(h2 - h1));
        return delta / dt <= maxHeadingChangeDegPerSec;
    }

    private static double speedBetween(GpsPoint a, GpsPoint b) {
        double dt = secondsBetween(a.getThoiGian(), b.getThoiGian());
        if (dt <= 0) {
            return 0.0;
        }
        return GeoUtils.haversine(a.getViDo(), a.getKinhDo(), b.getViDo(), b.getKinhDo()) / dt;
    }

    private static double secondsBetween(OffsetDateTime a, OffsetDateTime b) {
        return Math.abs(Duration.between(a, b).toNanos()) / 1_000_000_000.0;
    }

    private static double bearing(GpsPoint from, GpsPoint to) {
        double lat1 = Math.toRadians(from.getViDo());
        double lat2 = Math.toRadians(to.getViDo());
        double dLon = Math.toRadians(to.getKinhDo() - from.getKinhDo());
        double y = Math.sin(dLon) * Math.cos(lat2);
        double x = Math.cos(lat1) * Math.sin(lat2)
                - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
        return Math.toDegrees(Math.atan2(y, x));
    }

    private static double normalizeAngle(double deg) {
        double a = deg % 360.0;
        if (a > 180.0) {
            a -= 360.0;
        } else if (a < -180.0) {
            a += 360.0;
        }
        return a;
    }

    private static boolean hasValidCoordinates(GpsPoint p) {
        if (p == null) {
            return false;
        }
        double lat = p.getViDo();
        double lon = p.getKinhDo();
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    private GpsPoint selectInitialAnchor(List<GpsPoint> candidates) {
        if (candidates.size() <= 1) {
            return candidates.get(0);
        }

        int bestIdx = 0;
        int bestScore = -1;

        for (int i = 0; i < candidates.size(); i++) {
            GpsPoint ci = candidates.get(i);
            int score = 0;
            for (int j = 0; j < candidates.size(); j++) {
                if (i == j) {
                    continue;
                }
                if (isKinematicallyValid(ci, candidates.get(j), 0.0)) {
                    score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestIdx = i;
            }
        }
        return candidates.get(bestIdx);
    }
}

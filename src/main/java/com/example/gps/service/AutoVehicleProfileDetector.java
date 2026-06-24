package com.example.gps.service;

import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Suy luan tham so pipeline tu chinh du lieu GPS, tranh ep nguoi dung chon
 * mot loai phuong tien duy nhat cho ca hanh trinh.
 */
public final class AutoVehicleProfileDetector {

    private AutoVehicleProfileDetector() {
    }

    public static FrequentPlacesPipeline.Params detectParams(List<GpsPoint> points) {
        List<Double> speeds = observedSpeeds(points);
        if (speeds.isEmpty()) {
            return FrequentPlacesPipeline.Params.defaults();
        }

        double p95 = percentile(speeds, 0.95);
        double maxSpeedMps = speedCeiling(p95);
        double processNoise = maxSpeedMps >= 80.0 ? 0.10
                : maxSpeedMps >= 60.0 ? 0.05
                : maxSpeedMps >= 45.0 ? 0.02
                : 0.01;
        double measurementStd = maxSpeedMps >= 80.0 ? 15.0
                : maxSpeedMps >= 60.0 ? 10.0
                : 8.0;
        double stayRadius = maxSpeedMps >= 60.0 ? 100.0 : 80.0;
        double clusterRadius = maxSpeedMps >= 80.0 ? 500.0
                : maxSpeedMps >= 60.0 ? 120.0
                : 100.0;
        double maxHdop = maxSpeedMps >= 80.0 ? 8.0 : 5.0;

        return new FrequentPlacesPipeline.Params(
                maxHdop,
                maxSpeedMps,
                processNoise,
                measurementStd,
                stayRadius,
                180L,
                clusterRadius,
                1,
                true
        );
    }

    private static List<Double> observedSpeeds(List<GpsPoint> points) {
        List<Double> speeds = new ArrayList<>();
        if (points == null || points.size() < 2) {
            return speeds;
        }

        List<GpsPoint> sorted = points.stream()
                .filter(AutoVehicleProfileDetector::hasUsablePosition)
                .sorted(Comparator.comparing(GpsPoint::getThoiGian))
                .toList();

        for (int i = 1; i < sorted.size(); i++) {
            GpsPoint prev = sorted.get(i - 1);
            GpsPoint cur = sorted.get(i);
            double dt = Duration.between(prev.getThoiGian(), cur.getThoiGian()).toMillis() / 1000.0;
            if (dt <= 0) {
                continue;
            }
            double speed = GeoUtils.haversine(
                    prev.getViDo(), prev.getKinhDo(),
                    cur.getViDo(), cur.getKinhDo()) / dt;
            if (Double.isFinite(speed) && speed <= 150.0) {
                speeds.add(speed);
            }
        }
        speeds.sort(Double::compareTo);
        return speeds;
    }

    private static boolean hasUsablePosition(GpsPoint p) {
        if (p == null || p.getThoiGian() == null) {
            return false;
        }
        double lat = p.getViDo();
        double lon = p.getKinhDo();
        return lat >= -90.0 && lat <= 90.0 && lon >= -180.0 && lon <= 180.0;
    }

    private static double percentile(List<Double> sorted, double p) {
        int idx = (int) Math.floor((sorted.size() - 1) * p);
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, idx)));
    }

    private static double speedCeiling(double p95Speed) {
        if (p95Speed <= 12.0) {
            return 30.0;
        }
        if (p95Speed <= 30.0) {
            return 45.0;
        }
        if (p95Speed <= 45.0) {
            return 60.0;
        }
        return 100.0;
    }
}

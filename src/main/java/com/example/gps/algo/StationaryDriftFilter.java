package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Loc drift cham khi thiet bi dung yen — dung median/Hampel-style tren cua so cuc bo.
 *
 * <p>Neu diem lech xa median cua cua so lon hon {@code maxDisplacementMeters}
 * trong khi cua so co do phan tan thap (dang dung yen), diem do bi loai.</p>
 */
public class StationaryDriftFilter {

    private final int windowSize;
    private final double maxDisplacementMeters;

    private int removedCount;

    public StationaryDriftFilter(int windowSize, double maxDisplacementMeters) {
        this.windowSize = Math.max(3, windowSize);
        this.maxDisplacementMeters = maxDisplacementMeters;
    }

    public int getRemovedCount() {
        return removedCount;
    }

    public List<GpsPoint> filter(List<GpsPoint> input) {
        removedCount = 0;
        if (input == null || input.size() < windowSize) {
            return input == null ? List.of() : List.copyOf(input);
        }

        List<GpsPoint> pts = new ArrayList<>(input);
        pts.sort(Comparator.comparing(GpsPoint::getThoiGian));

        List<GpsPoint> result = new ArrayList<>();
        for (int i = 0; i < pts.size(); i++) {
            GpsPoint p = pts.get(i);
            if (!hasValidCoordinates(p)) {
                removedCount++;
                continue;
            }
            int from = Math.max(0, i - windowSize / 2);
            int to = Math.min(pts.size() - 1, i + windowSize / 2);
            if (to - from + 1 < 3) {
                result.add(p);
                continue;
            }

            // Tinh median/spread tren lang gieng, khong gom chinh diem dang xet
            double[] median = medianLatLonExcluding(pts, from, to, i);
            double spread = maxSpreadFromMedianExcluding(pts, from, to, i, median[0], median[1]);
            double dist = GeoUtils.haversine(median[0], median[1], p.getViDo(), p.getKinhDo());

            // Chi loc khi cum dang "dung yen" (spread thap) nhung diem hien tai drift xa
            if (spread <= maxDisplacementMeters * 0.6 && dist > maxDisplacementMeters) {
                removedCount++;
            } else {
                result.add(p);
            }
        }
        return result;
    }

    private static boolean hasValidCoordinates(GpsPoint p) {
        if (p == null || p.getThoiGian() == null) {
            return false;
        }
        double lat = p.getViDo();
        double lon = p.getKinhDo();
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180 && !(lat == 0 && lon == 0);
    }

    private static double[] medianLatLonExcluding(List<GpsPoint> pts, int from, int to, int exclude) {
        List<Double> lats = new ArrayList<>();
        List<Double> lons = new ArrayList<>();
        for (int j = from; j <= to; j++) {
            if (j == exclude) {
                continue;
            }
            GpsPoint p = pts.get(j);
            if (hasValidCoordinates(p)) {
                lats.add(p.getViDo());
                lons.add(p.getKinhDo());
            }
        }
        return new double[]{median(lats), median(lons)};
    }

    private static double median(List<Double> values) {
        if (values.isEmpty()) {
            return 0.0;
        }
        List<Double> sorted = new ArrayList<>(values);
        sorted.sort(Double::compare);
        int mid = sorted.size() / 2;
        if (sorted.size() % 2 == 0) {
            return (sorted.get(mid - 1) + sorted.get(mid)) / 2.0;
        }
        return sorted.get(mid);
    }

    private static double maxSpreadFromMedianExcluding(List<GpsPoint> pts, int from, int to,
                                                         int exclude, double medLat, double medLon) {
        double max = 0.0;
        for (int j = from; j <= to; j++) {
            if (j == exclude) {
                continue;
            }
            GpsPoint p = pts.get(j);
            if (!hasValidCoordinates(p)) {
                continue;
            }
            max = Math.max(max, GeoUtils.haversine(medLat, medLon, p.getViDo(), p.getKinhDo()));
        }
        return max;
    }
}

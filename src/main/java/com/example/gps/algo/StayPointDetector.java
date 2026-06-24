package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.model.WifiFingerprint;
import com.example.gps.model.WifiScanEntry;
import com.example.gps.util.GeoUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Phat hien diem dung (stay-point detection) theo y tuong cua Li et al. (2008),
 * "Mining user similarity based on location history".
 *
 * <p>Thuat toan: duyet tuan tu cac diem GPS. Tu diem i, mo rong sang cac diem
 * j > i chung nao chung con nam trong ban kinh {@code distThresholdMeters} so
 * voi diem i (anchor). Neu khoang thoi gian tu i den j cuoi cung >=
 * {@code timeThresholdSeconds} thi cum [i..j] tao thanh mot diem dung, voi toa
 * do la trung binh cong cac diem trong cum. Sau do tiep tuc tu j+1.</p>
 *
 * <p>Tham so dien hinh: ban kinh 50-200m, thoi gian toi thieu 10-30 phut.</p>
 *
 * <p>Tu phien ban nay, StayPointDetector cung thu thap du lieu WiFi va MaCell
 * tu cac GpsPoint trong moi diem dung de tao {@link WifiFingerprint} va
 * {@code dominantMaCell}.</p>
 */
public class StayPointDetector {

    private final double distThresholdMeters;
    private final long timeThresholdSeconds;

    /**
     * Neu true: sau moi buoc mo rong, anchor duoc cap nhat bang centroid cua [i..j].
     * Giam anh huong cua diem dau bi lech GPS.
     * Neu false (mac dinh): anchor co dinh tai pts[i] (hanh vi Li et al. 2008 goc).
     */
    private final boolean useSlidingCentroid;

    /**
     * Constructor tuong thich nguoc — su dung anchor co dinh (hanh vi cu).
     *
     * @param distThresholdMeters  ban kinh toi da (met) de coi la "dung yen mot cho"
     * @param timeThresholdSeconds thoi gian toi thieu (giay) de tinh la diem dung
     */
    public StayPointDetector(double distThresholdMeters, long timeThresholdSeconds) {
        this(distThresholdMeters, timeThresholdSeconds, false);
    }

    /**
     * @param distThresholdMeters  ban kinh toi da (met)
     * @param timeThresholdSeconds thoi gian toi thieu (giay)
     * @param useSlidingCentroid   neu true, anchor truot theo centroid cua cum hien tai
     */
    public StayPointDetector(double distThresholdMeters, long timeThresholdSeconds,
                             boolean useSlidingCentroid) {
        this.distThresholdMeters = distThresholdMeters;
        this.timeThresholdSeconds = timeThresholdSeconds;
        this.useSlidingCentroid   = useSlidingCentroid;
    }

    /**
     * @param points danh sach diem GPS (se duoc sap xep theo thoi gian)
     * @return danh sach diem dung phat hien duoc
     */
    public List<StayPoint> detect(List<GpsPoint> points) {
        List<StayPoint> result = new ArrayList<>();
        if (points == null || points.size() < 2) {
            return result;
        }

        // Sap xep theo thoi gian de dam bao dung thu tu.
        List<GpsPoint> pts = new ArrayList<>(points);
        pts.sort(Comparator.comparing(GpsPoint::getThoiGian));

        int n = pts.size();
        int i = 0;
        while (i < n) {
            int j = i + 1;

            // anchor: su dung anchor co dinh (pts[i]) hoac sliding centroid tuy cau hinh
            double anchorLat = pts.get(i).getViDo();
            double anchorLon = pts.get(i).getKinhDo();

            while (j < n) {
                GpsPoint pj = pts.get(j);
                double dist = GeoUtils.haversine(anchorLat, anchorLon,
                        pj.getViDo(), pj.getKinhDo());
                if (dist > distThresholdMeters) {
                    break;
                }
                j++;

                // Sliding centroid: cap nhat anchor sau moi buoc mo rong thanh cong.
                // Tat ca diem [i..j-1] duoc tinh trung binh -> giam sai lech do diem dau bi lech GPS.
                if (useSlidingCentroid) {
                    double[] centroid = computeCentroid(pts, i, j - 1);
                    anchorLat = centroid[0];
                    anchorLon = centroid[1];
                }
            }

            // Cum la [i .. j-1]
            int lastIndex = j - 1;
            OffsetDateTime arrival = pts.get(i).getThoiGian();
            OffsetDateTime departure = pts.get(lastIndex).getThoiGian();
            long durationSec = Duration.between(arrival, departure).getSeconds();

            if (durationSec >= timeThresholdSeconds && lastIndex > i) {
                result.add(buildStayPoint(pts, i, lastIndex, arrival, departure));
                i = j; // nhay qua toan bo cum
            } else {
                i++;   // khong du dieu kien -> tien 1 buoc
            }
        }
        return result;
    }

    /**
     * Tinh toa do trung tam (centroid) cua cac diem GPS trong khoang [from, to].
     *
     * @return mang [lat, lon] trung binh cong
     */
    private double[] computeCentroid(List<GpsPoint> pts, int from, int to) {
        double sumLat = 0, sumLon = 0;
        int count = to - from + 1;
        for (int k = from; k <= to; k++) {
            sumLat += pts.get(k).getViDo();
            sumLon += pts.get(k).getKinhDo();
        }
        return new double[]{sumLat / count, sumLon / count};
    }

    private StayPoint buildStayPoint(List<GpsPoint> pts, int from, int to,
                                     OffsetDateTime arrival, OffsetDateTime departure) {
        double sumLat = 0;
        double sumLon = 0;
        int count = 0;

        // Thu thap WiFi va MaCell tu cac GpsPoint trong diem dung
        WifiFingerprint.Builder wifiBuilder = new WifiFingerprint.Builder();
        Map<String, Integer> cellCounts = new HashMap<>();
        Map<String, Integer> tacCounts = new HashMap<>();

        for (int k = from; k <= to; k++) {
            GpsPoint p = pts.get(k);
            sumLat += p.getViDo();
            sumLon += p.getKinhDo();
            count++;

            // Thu thap WiFi scan data
            if (p.getDuLieuWifi() != null && !p.getDuLieuWifi().isBlank()) {
                List<WifiScanEntry> entries = WifiParser.parse(p.getDuLieuWifi());
                wifiBuilder.addScan(entries);
            }

            // Dem MaCell
            if (p.getMaCell() != null && !p.getMaCell().isBlank()) {
                cellCounts.put(p.getMaCell(), cellCounts.getOrDefault(p.getMaCell(), 0) + 1);
            }
            if (p.getTac() != null && !p.getTac().isBlank()) {
                tacCounts.put(p.getTac(), tacCounts.getOrDefault(p.getTac(), 0) + 1);
            }
        }

        // Tao WiFi fingerprint (co the rong neu khong co WiFi data)
        WifiFingerprint fingerprint = wifiBuilder.hasData() ? wifiBuilder.build() : null;

        // Tim MaCell xuat hien nhieu nhat
        String dominantCell = cellCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
        String dominantTac = tacCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        List<GpsPoint> clusterPoints = new ArrayList<>();
        for (int k = from; k <= to; k++) {
            clusterPoints.add(pts.get(k));
        }
        long durationSec = Duration.between(arrival, departure).getSeconds();
        var conf = StayPointConfidenceCalculator.compute(
                clusterPoints, durationSec, timeThresholdSeconds, fingerprint, dominantCell, dominantTac);

        return new StayPoint(sumLat / count, sumLon / count, arrival, departure, count,
                fingerprint, dominantCell, dominantTac,
                conf.confidence(), conf.signalQualityScore(), conf.dispersionMeters());
    }
}

package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.util.GeoUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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
 */
public class StayPointDetector {

    private final double distThresholdMeters;
    private final long timeThresholdSeconds;

    /**
     * @param distThresholdMeters  ban kinh toi da (met) de coi la "dung yen mot cho"
     * @param timeThresholdSeconds thoi gian toi thieu (giay) de tinh la diem dung
     */
    public StayPointDetector(double distThresholdMeters, long timeThresholdSeconds) {
        this.distThresholdMeters = distThresholdMeters;
        this.timeThresholdSeconds = timeThresholdSeconds;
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
            GpsPoint anchor = pts.get(i);

            while (j < n) {
                GpsPoint pj = pts.get(j);
                double dist = GeoUtils.haversine(
                        anchor.getViDo(), anchor.getKinhDo(),
                        pj.getViDo(), pj.getKinhDo());
                if (dist > distThresholdMeters) {
                    break; // da ra khoi ban kinh -> ket thuc cum tai j-1
                }
                j++;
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

    private StayPoint buildStayPoint(List<GpsPoint> pts, int from, int to,
                                     OffsetDateTime arrival, OffsetDateTime departure) {
        double sumLat = 0;
        double sumLon = 0;
        int count = 0;
        for (int k = from; k <= to; k++) {
            sumLat += pts.get(k).getViDo();
            sumLon += pts.get(k).getKinhDo();
            count++;
        }
        return new StayPoint(sumLat / count, sumLon / count, arrival, departure, count);
    }
}

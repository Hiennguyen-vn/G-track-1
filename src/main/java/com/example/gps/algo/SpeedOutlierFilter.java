package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Loc outlier theo TOC DO (kinematic filter) - buoc lam sach "Tang 1".
 *
 * <p>Y tuong: hai diem GPS lien tiep ma khoang cach / thoi gian cho ra van toc
 * VUOT NGUONG hop ly (vi du > 30 m/s ~ 108 km/h voi nguoi di bo/xe may) thi gan
 * nhu chac chan la nhiu thô (GPS "nhay"/teleport) -> loai bo.</p>
 *
 * <p>Thuat toan duyet tien voi mot "diem neo" (anchor) la diem hop le gan nhat:
 * <ul>
 *   <li>Giu diem dau lam neo.</li>
 *   <li>Voi moi diem ke tiep, tinh van toc so voi neo. Neu &le; nguong -> chap
 *       nhan va cap nhat neo; neu &gt; nguong -> loai (neo giu nguyen).</li>
 * </ul>
 * Cach nay xu ly tot cac "gai" don le. Han che: neu chinh diem dau la outlier
 * thi co the loai nham cac diem sau - voi du lieu that nen ket hop loc theo do
 * chinh xac (Acc/HDOP) hoac kiem tra ca hai phia.</p>
 */
public class SpeedOutlierFilter {

    /** Van toc toi da hop ly (m/s). Vuot nguong nay coi la nhieu thô. */
    private final double maxSpeedMps;

    private int removedCount = 0;

    /**
     * @param maxSpeedMps van toc toi da hop ly (m/s). Vi du 30 m/s ~ 108 km/h.
     */
    public SpeedOutlierFilter(double maxSpeedMps) {
        this.maxSpeedMps = maxSpeedMps;
    }

    /** So diem da bi loai o lan goi {@link #filter(List)} gan nhat. */
    public int getRemovedCount() {
        return removedCount;
    }

    /**
     * @param input danh sach diem GPS (se duoc sap xep theo thoi gian)
     * @return danh sach diem MOI da loai outlier (khong sua doi input)
     */
    public List<GpsPoint> filter(List<GpsPoint> input) {
        removedCount = 0;
        List<GpsPoint> result = new ArrayList<>();
        if (input == null || input.isEmpty()) {
            return result;
        }

        List<GpsPoint> pts = new ArrayList<>(input);
        pts.sort(Comparator.comparing(GpsPoint::getThoiGian));

        GpsPoint anchor = pts.get(0);
        result.add(anchor);

        for (int i = 1; i < pts.size(); i++) {
            GpsPoint p = pts.get(i);
            double dt = Duration.between(anchor.getThoiGian(), p.getThoiGian()).toNanos()
                    / 1_000_000_000.0;

            if (dt <= 0) {
                // Trung hoac lui thoi gian -> bo qua de tranh chia cho 0.
                removedCount++;
                continue;
            }

            double dist = GeoUtils.haversine(
                    anchor.getViDo(), anchor.getKinhDo(), p.getViDo(), p.getKinhDo());
            double speed = dist / dt;

            if (speed <= maxSpeedMps) {
                result.add(p);
                anchor = p;
            } else {
                removedCount++; // loai outlier, giu nguyen neo
            }
        }
        return result;
    }
}

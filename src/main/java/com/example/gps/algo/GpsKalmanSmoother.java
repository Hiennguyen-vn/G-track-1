package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lam tron quy dao GPS bang bo loc Kalman (mo hinh VAN TOC KHONG DOI).
 *
 * <p>Quy trinh:
 * <ol>
 *   <li>Sap xep cac diem theo thoi gian.</li>
 *   <li>Chuyen (lat, lon) sang toa do met cuc bo (Dong/Bac) so voi diem dau.</li>
 *   <li>Chay 2 bo loc {@link KalmanFilterCV} doc lap cho truc Dong va truc Bac:
 *       moi buoc gom predict(dt) roi update(z).</li>
 *   <li>Chuyen ket qua ve (lat, lon) va tra ve danh sach diem da lam tron.</li>
 * </ol>
 * Van toc ({@code VanToc}) cua diem dau ra duoc tinh lai tu uoc luong van toc
 * cua bo loc (km/h); cac truong khac giu nguyen tu diem goc.</p>
 *
 * <p>Dung lam buoc TIEN XU LY truoc {@link StayPointDetector}.</p>
 */
public class GpsKalmanSmoother {

    /** Mat do pho nhieu qua trinh q (m^2/s^3). */
    private final double processNoise;

    /** Do lech chuan cua phep do vi tri (m). r = measurementStd^2. */
    private final double measurementStdMeters;

    /** Do lech chuan van toc ban dau (m/s) - de lon vi chua biet huong/toc do. */
    private final double initialVelStdMps;

    /**
     * @param processNoise          q (m^2/s^3): lon -> bam sat do, nho -> muot hon
     * @param measurementStdMeters  sai so do vi tri ky vong (m), vi du 8m
     */
    public GpsKalmanSmoother(double processNoise, double measurementStdMeters) {
        this(processNoise, measurementStdMeters, 10.0);
    }

    public GpsKalmanSmoother(double processNoise, double measurementStdMeters,
                             double initialVelStdMps) {
        this.processNoise = processNoise;
        this.measurementStdMeters = measurementStdMeters;
        this.initialVelStdMps = initialVelStdMps;
    }

    /**
     * @param input danh sach diem GPS (se duoc sap xep theo thoi gian)
     * @return danh sach diem MOI da lam tron (khong sua doi input)
     */
    public List<GpsPoint> smooth(List<GpsPoint> input) {
        List<GpsPoint> out = new ArrayList<>();
        if (input == null || input.isEmpty()) {
            return out;
        }
        List<GpsPoint> pts = new ArrayList<>(input);
        pts.sort(Comparator.comparing(GpsPoint::getThoiGian));

        double refLat = pts.get(0).getViDo();
        double refLon = pts.get(0).getKinhDo();

        KalmanFilterCV kfEast = new KalmanFilterCV(processNoise);
        KalmanFilterCV kfNorth = new KalmanFilterCV(processNoise);

        double r = measurementStdMeters * measurementStdMeters;
        double velVar = initialVelStdMps * initialVelStdMps;

        OffsetDateTime prevTime = null;

        for (GpsPoint p : pts) {
            double[] en = GeoUtils.toLocalEastNorth(p.getViDo(), p.getKinhDo(), refLat, refLon);

            if (!kfEast.isInitialized()) {
                kfEast.initialize(en[0], r, velVar);
                kfNorth.initialize(en[1], r, velVar);
                prevTime = p.getThoiGian();
                // Diem dau tien: giu nguyen toa do do duoc.
                out.add(copyWith(p, p.getViDo(), p.getKinhDo(), p.getVanToc()));
                continue;
            }

            double dt = seconds(prevTime, p.getThoiGian());
            if (dt <= 0) {
                dt = 1e-3; // chong truong hop trung/lui thoi gian
            }

            // Adaptive Q: giam process noise khi thiet bi dung yen
            // Toc do < 0.3 m/s (~1 km/h) coi la dung yen -> Q * 0.01 de giam tich luy uncertainty
            // Khi di chuyen tro lai, Q binh thuong de bam sat do hieu qua
            double estimatedSpeed = Math.hypot(kfEast.getVelocity(), kfNorth.getVelocity());
            double adaptiveQ = estimatedSpeed < 0.3 ? processNoise * 0.01 : processNoise;

            kfEast.predictWithNoise(dt, adaptiveQ);
            kfNorth.predictWithNoise(dt, adaptiveQ);

            // Adaptive measurement noise: neu diem co HDOP, tang r ty le voi HDOP^2.
            // HDOP thap (dinh vi tot) -> r nho -> Kalman tin phep do hon.
            // HDOP cao (dinh vi kem) -> r lon -> Kalman nghi ngo phep do, bam sat du doan.
            // Neu hdop null hoac <= 0: hdopFactor = 1.0 (hanh vi cu, khong doi).
            double hdopFactor = (p.getHdop() != null && p.getHdop() > 0)
                    ? p.getHdop()
                    : 1.0;
            double rDynamic = (measurementStdMeters * hdopFactor) * (measurementStdMeters * hdopFactor);

            kfEast.update(en[0], rDynamic);
            kfNorth.update(en[1], rDynamic);

            double[] latLon = GeoUtils.fromLocalEastNorth(
                    kfEast.getPosition(), kfNorth.getPosition(), refLat, refLon);

            double speedMps = Math.hypot(kfEast.getVelocity(), kfNorth.getVelocity());
            double speedKmh = speedMps * 3.6;

            out.add(copyWith(p, round6(latLon[0]), round6(latLon[1]), round2(speedKmh)));
            prevTime = p.getThoiGian();
        }
        return out;
    }

    private static double seconds(OffsetDateTime a, OffsetDateTime b) {
        return Duration.between(a, b).toNanos() / 1_000_000_000.0;
    }

    /** Tao ban sao GpsPoint, ghi de toa do va van toc; giu nguyen cac truong con lai. */
    private static GpsPoint copyWith(GpsPoint src, double lat, double lon, double speedKmh) {
        GpsPoint p = new GpsPoint();
        p.setMaThietBiKichHoat(src.getMaThietBiKichHoat());
        p.setMaDonViHC(src.getMaDonViHC());
        p.setImei(src.getImei());
        p.setViDo(lat);
        p.setKinhDo(lon);
        p.setThoiGian(src.getThoiGian());
        p.setDoCao(src.getDoCao());
        p.setVanToc(speedKmh);
        p.setSoBuocChan(src.getSoBuocChan());
        p.setTrangThaiNguoi(src.getTrangThaiNguoi());
        p.setAcc(src.getAcc());
        p.setMaCell(src.getMaCell());
        p.setTac(src.getTac());
        p.setMaDoiTuong(src.getMaDoiTuong());
        p.setHdop(src.getHdop());
        return p;
    }

    private static double round6(double v) {
        return Math.round(v * 1_000_000.0) / 1_000_000.0;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}

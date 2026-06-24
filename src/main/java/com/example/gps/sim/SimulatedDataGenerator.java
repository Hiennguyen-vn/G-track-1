package com.example.gps.sim;

import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Bo SINH DU LIEU GPS MO PHONG cho muc dich hoc tap / kiem thu thuat toan.
 *
 * <p>Tao quy dao cua MOT thiet bi gia lap trong nhieu ngay, voi cac dia diem
 * lap lai (nha, co quan, quan an, quan ca phe) va cac doan di chuyen giua chung,
 * lay mau moi 10 giay. Co them nhieu GPS (jitter) de giong thuc te.</p>
 *
 * <p>KHONG dung du lieu that cua bat ky ca nhan nao.</p>
 */
public class SimulatedDataGenerator {

    /** Tan suat lay mau (giay). */
    public static final int SAMPLING_SECONDS = 10;

    /** Mot dia diem co dinh trong lich sinh hoat mo phong. */
    public static final class Place {
        final String name;
        final double lat;
        final double lon;

        public Place(String name, double lat, double lon) {
            this.name = name;
            this.lat = lat;
            this.lon = lon;
        }

        public String name() {
            return name;
        }

        public double lat() {
            return lat;
        }

        public double lon() {
            return lon;
        }
    }

    // Cac dia diem mau (khu vuc Ha Noi, toa do gia dinh).
    private final Place home = new Place("Nha", 21.021180, 105.790680);
    private final Place work = new Place("Co quan", 21.030500, 105.782500);
    private final Place lunchSpot = new Place("Quan an trua", 21.029800, 105.784000);
    private final Place dinnerSpot = new Place("Quan an toi", 21.019500, 105.793000);
    private final Place cafe = new Place("Quan ca phe", 21.025000, 105.788000);

    private final String maThietBiKichHoat = "96d17c98-b296-4b04-ba8b-656f3282f181";
    private final String maDonViHC = "00175";
    private final String imei = "861993088376094";
    private final String maDoiTuong = "c214de37-269d-4786-ba1a-7b3b4ccc7bcd";

    private final Random random;
    private int cumulativeSteps = 0;

    /** Xac suat mot diem bi tro thanh nhieu thô (GPS "nhay"). 0 = tat. */
    private double outlierProbability = 0.0;

    public SimulatedDataGenerator(long seed) {
        this.random = new Random(seed);
    }

    /**
     * Bat che do inject nhieu thô (outlier) de demo buoc loc theo toc do.
     *
     * @param probability xac suat moi diem bi "nhay" vi tri (vi du 0.001)
     */
    public void setOutlierProbability(double probability) {
        this.outlierProbability = probability;
    }

    /** Danh sach dia diem "su that" dung de doi chieu / kiem chung thuat toan. */
    public List<Place> knownPlaces() {
        return List.of(home, work, lunchSpot, dinnerSpot, cafe);
    }

    /**
     * Sinh du lieu cho {@code days} ngay, bat dau tu {@code startDate}.
     *
     * @return danh sach diem GPS theo thu tu thoi gian
     */
    public List<GpsPoint> generate(LocalDate startDate, int days) {
        List<GpsPoint> points = new ArrayList<>();
        for (int d = 0; d < days; d++) {
            LocalDate date = startDate.plusDays(d);
            boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY
                    || date.getDayOfWeek() == DayOfWeek.SUNDAY;
            OffsetDateTime dayStart = date.atStartOfDay().atOffset(ZoneOffset.UTC);
            if (weekend) {
                generateWeekend(points, dayStart);
            } else {
                generateWeekday(points, dayStart);
            }
        }
        if (outlierProbability > 0) {
            injectOutliers(points);
        }
        return points;
    }

    /**
     * Inject nhieu thô: voi xac suat {@code outlierProbability}, doi vi tri mot
     * diem di mot khoang lon (100-1500m) de gia lap GPS "nhay". Dung de demo
     * buoc {@link com.example.gps.algo.SpeedOutlierFilter}.
     */
    private void injectOutliers(List<GpsPoint> points) {
        for (GpsPoint p : points) {
            if (random.nextDouble() < outlierProbability) {
                double jumpMeters = 500 + random.nextDouble() * 1500; // 500..2000m (nhieu thô ro ret)
                double bearing = random.nextDouble() * 2 * Math.PI;
                double dNorth = jumpMeters * Math.cos(bearing);
                double dEast = jumpMeters * Math.sin(bearing);
                double dLat = dNorth / 111_320.0;
                double dLon = dEast / (111_320.0 * Math.cos(Math.toRadians(p.getViDo())));
                p.setViDo(round(p.getViDo() + dLat, 6));
                p.setKinhDo(round(p.getKinhDo() + dLon, 6));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Lich ngay thuong (di lam)
    // ---------------------------------------------------------------------
    private void generateWeekday(List<GpsPoint> out, OffsetDateTime day0) {
        OffsetDateTime cursor = day0;

        // O nha den 07:30
        cursor = emitStay(out, home, cursor, day0.plusHours(7).plusMinutes(30));
        // Di lam
        cursor = emitTrip(out, home, work, cursor, 8.0);
        // Lam viec buoi sang den 11:45
        cursor = emitStay(out, work, cursor, day0.plusHours(11).plusMinutes(45));
        // Di an trua
        cursor = emitTrip(out, work, lunchSpot, cursor, 6.0);
        cursor = emitStay(out, lunchSpot, cursor, day0.plusHours(12).plusMinutes(35));
        // Quay lai co quan
        cursor = emitTrip(out, lunchSpot, work, cursor, 6.0);
        // Lam viec buoi chieu den 17:30
        cursor = emitStay(out, work, cursor, day0.plusHours(17).plusMinutes(30));
        // Ve nha
        cursor = emitTrip(out, work, home, cursor, 8.0);
        cursor = emitStay(out, home, cursor, day0.plusHours(19).plusMinutes(0));

        // Mot so toi di an ngoai (ngau nhien ~50%)
        if (random.nextDouble() < 0.5) {
            cursor = emitTrip(out, home, dinnerSpot, cursor, 6.0);
            cursor = emitStay(out, dinnerSpot, cursor, day0.plusHours(20).plusMinutes(30));
            cursor = emitTrip(out, dinnerSpot, home, cursor, 6.0);
        }

        // O nha den het ngay (00:00 hom sau)
        emitStay(out, home, cursor, day0.plusDays(1));
    }

    // ---------------------------------------------------------------------
    // Lich cuoi tuan (o nha nhieu hon, di ca phe)
    // ---------------------------------------------------------------------
    private void generateWeekend(List<GpsPoint> out, OffsetDateTime day0) {
        OffsetDateTime cursor = day0;

        // O nha den 09:30
        cursor = emitStay(out, home, cursor, day0.plusHours(9).plusMinutes(30));
        // Di ca phe
        cursor = emitTrip(out, home, cafe, cursor, 5.0);
        cursor = emitStay(out, cafe, cursor, day0.plusHours(11).plusMinutes(0));
        // Ve nha
        cursor = emitTrip(out, cafe, home, cursor, 5.0);
        cursor = emitStay(out, home, cursor, day0.plusHours(18).plusMinutes(30));

        // Toi cuoi tuan thuong di an ngoai (~70%)
        if (random.nextDouble() < 0.7) {
            cursor = emitTrip(out, home, dinnerSpot, cursor, 6.0);
            cursor = emitStay(out, dinnerSpot, cursor, day0.plusHours(20).plusMinutes(0));
            cursor = emitTrip(out, dinnerSpot, home, cursor, 6.0);
        }

        emitStay(out, home, cursor, day0.plusDays(1));
    }

    // ---------------------------------------------------------------------
    // Sinh diem khi DUNG tai mot dia diem (tu 'from' den truoc 'until')
    // ---------------------------------------------------------------------
    private OffsetDateTime emitStay(List<GpsPoint> out, Place place,
                                    OffsetDateTime from, OffsetDateTime until) {
        OffsetDateTime t = from;
        while (t.isBefore(until)) {
            double[] jittered = jitter(place.lat, place.lon, 6.0); // nhieu ~6m khi dung yen
            out.add(buildPoint(jittered[0], jittered[1], t, 0.0, randomStepsWhileStill()));
            t = t.plusSeconds(SAMPLING_SECONDS);
        }
        return t;
    }

    // ---------------------------------------------------------------------
    // Sinh diem khi DI CHUYEN tu 'from' den 'to' voi toc do speedMps (m/s)
    // ---------------------------------------------------------------------
    private OffsetDateTime emitTrip(List<GpsPoint> out, Place from, Place to,
                                    OffsetDateTime start, double speedMps) {
        double distance = GeoUtils.haversine(from.lat, from.lon, to.lat, to.lon);
        double durationSec = Math.max(SAMPLING_SECONDS, distance / speedMps);
        int steps = (int) Math.ceil(durationSec / SAMPLING_SECONDS);

        OffsetDateTime t = start;
        for (int i = 1; i <= steps; i++) {
            double frac = (double) i / steps;
            double lat = from.lat + (to.lat - from.lat) * frac;
            double lon = from.lon + (to.lon - from.lon) * frac;
            double[] jittered = jitter(lat, lon, 4.0); // nhieu ~4m khi di chuyen
            double speedKmh = speedMps * 3.6 + random.nextGaussian() * 2.0;
            out.add(buildPoint(jittered[0], jittered[1], t,
                    Math.max(0, speedKmh), randomStepsWhileMoving()));
            t = t.plusSeconds(SAMPLING_SECONDS);
        }
        return t;
    }

    // ---------------------------------------------------------------------
    // Tien ich
    // ---------------------------------------------------------------------

    /** Them nhieu GPS Gaussian voi do lech chuan stdMeters. */
    private double[] jitter(double lat, double lon, double stdMeters) {
        double dNorth = random.nextGaussian() * stdMeters;
        double dEast = random.nextGaussian() * stdMeters;
        double dLat = dNorth / 111_320.0;
        double dLon = dEast / (111_320.0 * Math.cos(Math.toRadians(lat)));
        return new double[]{lat + dLat, lon + dLon};
    }

    private int randomStepsWhileStill() {
        cumulativeSteps += random.nextInt(3); // 0..2 buoc moi mau khi dung
        return cumulativeSteps;
    }

    private int randomStepsWhileMoving() {
        cumulativeSteps += 8 + random.nextInt(8); // 8..15 buoc moi mau khi di
        return cumulativeSteps;
    }

    private GpsPoint buildPoint(double lat, double lon, OffsetDateTime time,
                                double speedKmh, int steps) {
        GpsPoint p = new GpsPoint();
        p.setMaThietBiKichHoat(maThietBiKichHoat);
        p.setMaDonViHC(maDonViHC);
        p.setImei(imei);
        p.setViDo(round(lat, 6));
        p.setKinhDo(round(lon, 6));
        p.setThoiGian(time);
        p.setDoCao(0.0);
        p.setVanToc(round(speedKmh, 2));
        p.setSoBuocChan(steps);
        p.setTrangThaiNguoi(0);
        p.setAcc(0);
        p.setMaCell("0187550c");
        p.setTac("3ea3");
        p.setMaDoiTuong(maDoiTuong);
        p.setHdop(randomHdop());
        return p;
    }

    /**
     * Sinh gia tri HDOP gia lap: phan lon tot (~0.8-2.5), nhung voi xac suat
     * nho cho ra HDOP xau (6-25) de demo buoc loc theo do chinh xac.
     */
    private double randomHdop() {
        if (random.nextDouble() < 0.03) {        // ~3% ban ghi do chinh xac kem
            return round(6 + random.nextDouble() * 19, 1);   // 6.0 .. 25.0
        }
        double good = 0.8 + Math.abs(random.nextGaussian()) * 0.6; // ~0.8 .. ~2.5
        return round(Math.min(good, 3.0), 1);
    }

    private static double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }
}

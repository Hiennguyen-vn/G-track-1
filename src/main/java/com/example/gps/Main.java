package com.example.gps;

import com.example.gps.algo.AccuracyFilter;
import com.example.gps.algo.GpsKalmanSmoother;
import com.example.gps.algo.SpeedOutlierFilter;
import com.example.gps.algo.StayPointClusterer;
import com.example.gps.algo.StayPointDetector;
import com.example.gps.model.FrequentLocation;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.sim.SimulatedDataGenerator;
import com.example.gps.util.GeoUtils;
import com.example.gps.util.JsonIO;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Demo pipeline "Tim diem thuong den" tren DU LIEU MO PHONG:
 *
 *   1) Sinh du lieu GPS gia (nhieu ngay) -> ghi ra JSON
 *   2) Doc lai JSON
 *   3) Phat hien diem dung (stay-point detection)
 *   4) Gom cum diem dung (DBSCAN) -> cac dia diem thuong den
 *   5) In ket qua + xuat file SQL nap vao bang frequent_locations
 *
 * Chay:  mvn -q compile exec:java
 */
public class Main {

    // ----- Tham so demo -----
    private static final long SEED = 42L;
    private static final LocalDate START_DATE = LocalDate.of(2026, 4, 20); // thu Hai
    private static final int DAYS = 7;

    // Stay-point detection: ban kinh 80m, toi thieu 15 phut
    private static final double SP_DIST_M = 80.0;
    private static final long SP_TIME_S = 15 * 60;

    // Kalman smoother (tien xu ly lam tron nhieu):
    //   - processNoise q (m^2/s^3): lon -> bam sat do; nho -> muot hon
    //   - measurementStd (m): sai so do vi tri ky vong
    private static final double KF_PROCESS_NOISE = 0.01;
    private static final double KF_MEASUREMENT_STD = 8.0;

    // Tang 1 - loc outlier theo toc do: vuot 30 m/s (~108 km/h) coi la nhieu thô
    private static final double MAX_SPEED_MPS = 30.0;
    // Tang 1 - loc theo do chinh xac: loai ban ghi co HDOP > nguong
    private static final double MAX_HDOP = 5.0;
    // Xac suat inject nhieu thô vao du lieu mo phong (de demo buoc loc toc do)
    private static final double OUTLIER_PROBABILITY = 0.001;

    // DBSCAN: lan can 100m, toi thieu 2 lan ghe de thanh "diem thuong den"
    private static final double DBSCAN_EPS_M = 100.0;
    private static final int DBSCAN_MIN_PTS = 2;

    private static final Path OUT_DIR = Path.of("data");
    private static final Path RAW_JSON = OUT_DIR.resolve("gps_simulated.json");
    private static final Path SMOOTHED_JSON = OUT_DIR.resolve("gps_smoothed.json");
    private static final Path FREQ_SQL = OUT_DIR.resolve("frequent_locations.sql");

    public static void main(String[] args) throws IOException {
        Files.createDirectories(OUT_DIR);

        // 1) Sinh du lieu mo phong (co inject mot it nhieu thô de demo loc toc do)
        SimulatedDataGenerator generator = new SimulatedDataGenerator(SEED);
        generator.setOutlierProbability(OUTLIER_PROBABILITY);
        List<GpsPoint> simulated = generator.generate(START_DATE, DAYS);
        JsonIO.writePoints(RAW_JSON, simulated);
        System.out.printf("[1] Da sinh %,d diem GPS mo phong (%d ngay) -> %s%n",
                simulated.size(), DAYS, RAW_JSON.toAbsolutePath());

        // 2) Doc lai tu file (mo phong luong doc du lieu that)
        List<GpsPoint> rawPoints = JsonIO.readPoints(RAW_JSON);
        System.out.printf("[2] Doc lai %,d diem tu JSON%n", rawPoints.size());

        // 2.3) TANG 1: loc theo do chinh xac (loai ban ghi HDOP kem) - chay DAU TIEN
        AccuracyFilter accuracyFilter = new AccuracyFilter(MAX_HDOP);
        List<GpsPoint> accFiltered = accuracyFilter.filter(rawPoints);
        System.out.printf("[2.3] Loc do chinh xac (HDOP>%.0f): loai %d diem, con %,d diem%n",
                MAX_HDOP, accuracyFilter.getRemovedCount(), accFiltered.size());

        // 2.4) TANG 1: loc outlier theo toc do (loai bo GPS "nhay") - chay TRUOC Kalman
        SpeedOutlierFilter speedFilter = new SpeedOutlierFilter(MAX_SPEED_MPS);
        List<GpsPoint> cleaned = speedFilter.filter(accFiltered);
        System.out.printf("[2.4] Loc toc do (>%.0f m/s): loai %d diem outlier, con %,d diem%n",
                MAX_SPEED_MPS, speedFilter.getRemovedCount(), cleaned.size());

        // 2.5) TIEN XU LY: lam tron nhieu bang Kalman Filter (van toc khong doi)
        GpsKalmanSmoother smoother = new GpsKalmanSmoother(KF_PROCESS_NOISE, KF_MEASUREMENT_STD);
        List<GpsPoint> points = smoother.smooth(cleaned);
        JsonIO.writePoints(SMOOTHED_JSON, points);
        double jitterRaw = avgConsecutiveDistance(rawPoints);
        double jitterClean = avgConsecutiveDistance(cleaned);
        double jitterSmooth = avgConsecutiveDistance(points);
        System.out.printf(
                "[2.5] Loc Kalman (q=%.3f, do_do=%.0fm): nhieu trung binh %.2fm (tho) -> %.2fm (sau loc Tang 1) -> %.2fm (sau Kalman) -> %s%n",
                KF_PROCESS_NOISE, KF_MEASUREMENT_STD, jitterRaw, jitterClean, jitterSmooth,
                SMOOTHED_JSON.toAbsolutePath());

        // 3) Phat hien diem dung (tren du lieu DA LAM TRON)
        StayPointDetector detector = new StayPointDetector(SP_DIST_M, SP_TIME_S);
        List<StayPoint> stayPoints = detector.detect(points);
        System.out.printf("[3] Phat hien %d diem dung (ban kinh %.0fm, toi thieu %d phut)%n",
                stayPoints.size(), SP_DIST_M, SP_TIME_S / 60);

        // 4) Gom cum -> dia diem thuong den
        StayPointClusterer clusterer = new StayPointClusterer(DBSCAN_EPS_M, DBSCAN_MIN_PTS);
        List<FrequentLocation> locations = clusterer.cluster(stayPoints);
        System.out.printf("[4] Gom cum DBSCAN (eps %.0fm, minPts %d) -> %d dia diem thuong den%n%n",
                DBSCAN_EPS_M, DBSCAN_MIN_PTS, locations.size());

        // 5) In ket qua
        printResults(locations, generator);

        // 6) Xuat SQL
        writeFrequentLocationsSql(locations, generator);
        System.out.printf("%n[5] Da xuat lenh INSERT -> %s%n", FREQ_SQL.toAbsolutePath());
    }

    /** Khoang cach trung binh giua cac diem lien tiep (m) - dung lam chi so muc nhieu. */
    private static double avgConsecutiveDistance(List<GpsPoint> points) {
        if (points == null || points.size() < 2) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 1; i < points.size(); i++) {
            GpsPoint a = points.get(i - 1);
            GpsPoint b = points.get(i);
            sum += GeoUtils.haversine(a.getViDo(), a.getKinhDo(), b.getViDo(), b.getKinhDo());
        }
        return sum / (points.size() - 1);
    }

    private static void printResults(List<FrequentLocation> locations,
                                     SimulatedDataGenerator generator) {
        System.out.println("=== DIA DIEM THUONG DEN (sap xep theo so lan ghe) ===");
        System.out.printf("%-4s %-12s %-12s %-9s %-14s %-22s%n",
                "#", "ViDo", "KinhDo", "SoLanGhe", "TongTG(phut)", "GanVoiDiaDiemThat");
        System.out.println("-".repeat(80));
        for (FrequentLocation loc : locations) {
            String nearest = nearestKnownPlace(loc, generator);
            System.out.printf("%-4d %-12.6f %-12.6f %-9d %-14d %-22s%n",
                    loc.getClusterId(), loc.getLat(), loc.getLon(),
                    loc.getVisitCount(), loc.getTotalDwellMinutes(), nearest);
        }
    }

    /**
     * Doi chieu cum voi cac dia diem "su that" cua bo sinh (chi de KIEM CHUNG
     * tren du lieu mo phong; voi du lieu that ban se dung reverse geocoding).
     */
    private static String nearestKnownPlace(FrequentLocation loc,
                                            SimulatedDataGenerator generator) {
        SimulatedDataGenerator.Place best = null;
        double bestDist = Double.MAX_VALUE;
        for (SimulatedDataGenerator.Place p : generator.knownPlaces()) {
            double d = GeoUtils.haversine(loc.getLat(), loc.getLon(), p.lat(), p.lon());
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        if (best == null) {
            return "?";
        }
        return String.format("%s (~%.0fm)", best.name(), bestDist);
    }

    private static void writeFrequentLocationsSql(List<FrequentLocation> locations,
                                                  SimulatedDataGenerator generator)
            throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("-- Sinh tu demo (DU LIEU MO PHONG). Nap vao bang frequent_locations.\n");
        String maDoiTuong = "c214de37-269d-4786-ba1a-7b3b4ccc7bcd";
        for (FrequentLocation loc : locations) {
            String label = nearestKnownPlace(loc, generator).replace("'", "''");
            sb.append(String.format(
                    "INSERT INTO frequent_locations "
                  + "(ma_doi_tuong, cluster_id, lat, lon, visit_count, total_dwell_minutes, "
                  + "first_seen, last_seen, label) VALUES "
                  + "('%s', %d, %.6f, %.6f, %d, %d, '%s', '%s', '%s')\n"
                  + "ON CONFLICT (ma_doi_tuong, cluster_id) DO UPDATE SET "
                  + "visit_count = EXCLUDED.visit_count, "
                  + "total_dwell_minutes = EXCLUDED.total_dwell_minutes, "
                  + "last_seen = EXCLUDED.last_seen;\n",
                    maDoiTuong, loc.getClusterId(), loc.getLat(), loc.getLon(),
                    loc.getVisitCount(), loc.getTotalDwellMinutes(),
                    loc.getFirstSeen(), loc.getLastSeen(), label));
        }
        Files.writeString(FREQ_SQL, sb.toString(), StandardCharsets.UTF_8);
    }
}

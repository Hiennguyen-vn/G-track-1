package com.example.gps.service;

import com.example.gps.algo.AccuracyFilter;
import com.example.gps.algo.GpsKalmanSmoother;
import com.example.gps.algo.SpeedOutlierFilter;
import com.example.gps.algo.StayPointClusterer;
import com.example.gps.algo.StayPointDetector;
import com.example.gps.model.FrequentLocation;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;

import java.util.List;

/**
 * Pipeline "Tim diem thuong den" dung chung cho ca CLI (Main) va REST API.
 *
 * <p>Cac buoc: loc HDOP -&gt; loc toc do -&gt; lam tron Kalman -&gt; phat hien
 * diem dung -&gt; gom cum DBSCAN. Toan bo tham so duoc cau hinh qua {@link Params}.</p>
 *
 * <p>Lop nay thuan tuy (khong phu thuoc framework) de de tai su dung va kiem thu.</p>
 */
public class FrequentPlacesPipeline {

    /** Tham so cau hinh cho toan bo pipeline. */
    public record Params(
            double maxHdop,
            double maxSpeedMps,
            double kfProcessNoise,
            double kfMeasurementStd,
            double spDistMeters,
            long spTimeSeconds,
            double dbscanEpsMeters,
            int dbscanMinPts) {

        /** Bo tham so mac dinh hop ly cho nguoi di bo, mau 10s. */
        public static Params defaults() {
            return new Params(5.0, 30.0, 0.01, 8.0, 80.0, 15 * 60, 100.0, 2);
        }
    }

    /** Ket qua pipeline, gom cac danh sach trung gian de tien bao cao/kiem chung. */
    public record Result(
            int rawCount,
            int accuracyRemoved,
            List<GpsPoint> accuracyFiltered,
            int speedRemoved,
            List<GpsPoint> cleaned,
            List<GpsPoint> smoothed,
            List<StayPoint> stayPoints,
            List<FrequentLocation> locations) {
    }

    private final Params params;

    public FrequentPlacesPipeline(Params params) {
        this.params = params;
    }

    public Params getParams() {
        return params;
    }

    /**
     * Chay toan bo pipeline tren danh sach diem GPS tho.
     *
     * @param rawPoints du lieu GPS dau vao (khong bi sua doi)
     * @return ket qua gom cac buoc trung gian + danh sach dia diem thuong den
     */
    public Result run(List<GpsPoint> rawPoints) {
        int rawCount = rawPoints == null ? 0 : rawPoints.size();

        AccuracyFilter accuracyFilter = new AccuracyFilter(params.maxHdop());
        List<GpsPoint> accuracyFiltered = accuracyFilter.filter(rawPoints);

        SpeedOutlierFilter speedFilter = new SpeedOutlierFilter(params.maxSpeedMps());
        List<GpsPoint> cleaned = speedFilter.filter(accuracyFiltered);

        GpsKalmanSmoother smoother =
                new GpsKalmanSmoother(params.kfProcessNoise(), params.kfMeasurementStd());
        List<GpsPoint> smoothed = smoother.smooth(cleaned);

        StayPointDetector detector =
                new StayPointDetector(params.spDistMeters(), params.spTimeSeconds());
        List<StayPoint> stayPoints = detector.detect(smoothed);

        StayPointClusterer clusterer =
                new StayPointClusterer(params.dbscanEpsMeters(), params.dbscanMinPts());
        List<FrequentLocation> locations = clusterer.cluster(stayPoints);

        return new Result(
                rawCount,
                accuracyFilter.getRemovedCount(), accuracyFiltered,
                speedFilter.getRemovedCount(), cleaned,
                smoothed,
                stayPoints,
                locations);
    }
}

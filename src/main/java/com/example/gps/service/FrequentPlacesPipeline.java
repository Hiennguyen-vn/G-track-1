package com.example.gps.service;

import com.example.gps.algo.AlgorithmTuning;
import com.example.gps.domain.DeviceTrack;
import com.example.gps.model.FrequentLocation;
import com.example.gps.model.FrequentRoute;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.pipeline.DefaultPipelineStages;
import com.example.gps.pipeline.DefaultPipelineStages.StageBundle;
import com.example.gps.pipeline.PipelineMetrics;
import com.example.gps.pipeline.PointFilterStage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.List;
import java.util.UUID;

/**
 * Pipeline "Tim diem thuong den" dung chung cho ca CLI (Main) va REST API.
 */
public class FrequentPlacesPipeline {

    private static final Logger log = LoggerFactory.getLogger(FrequentPlacesPipeline.class);

    /** Tham so cau hinh cho toan bo pipeline. */
    public record Params(
            double maxHdop,
            double maxSpeedMps,
            double kfProcessNoise,
            double kfMeasurementStd,
            double spDistMeters,
            long spTimeSeconds,
            double dbscanEpsMeters,
            int dbscanMinPts,
            boolean useSlidingCentroid) {

        public static Params defaults() {
            return new Params(5.0, 30.0, 0.01, 8.0, 80.0, 3 * 60, 100.0, 1, true);
        }
    }

    /** Ket qua pipeline, gom cac danh sach trung gian de tien bao cao/kiem chung. */
    public record Result(
            int rawCount,
            int accuracyRemoved,
            List<GpsPoint> accuracyFiltered,
            int speedRemoved,
            int driftRemoved,
            List<GpsPoint> cleaned,
            List<GpsPoint> smoothed,
            List<StayPoint> stayPoints,
            List<FrequentLocation> locations,
            List<FrequentRoute> routes,
            String pipelineRunId) {

        /** Tuong thich nguoc — khong co driftRemoved / pipelineRunId. */
        public Result(int rawCount, int accuracyRemoved, List<GpsPoint> accuracyFiltered,
                      int speedRemoved, List<GpsPoint> cleaned, List<GpsPoint> smoothed,
                      List<StayPoint> stayPoints, List<FrequentLocation> locations,
                      List<FrequentRoute> routes) {
            this(rawCount, accuracyRemoved, accuracyFiltered, speedRemoved, 0,
                    cleaned, smoothed, stayPoints, locations, routes, null);
        }
    }

    private final Params params;
    private final StageBundle stages;
    private final GeocodingService geocodingService;
    private final PipelineMetrics metrics;

    public FrequentPlacesPipeline(Params params) {
        this(params, null);
    }

    public FrequentPlacesPipeline(Params params, GeocodingService geocodingService) {
        this(params, DefaultPipelineStages.fromParams(params, geocodingService), geocodingService);
    }

    public FrequentPlacesPipeline(Params params, StageBundle stages, GeocodingService geocodingService) {
        this(params, stages, geocodingService, AlgorithmTuning.defaults(), PipelineMetrics.NOOP);
    }

    public FrequentPlacesPipeline(Params params, StageBundle stages,
                                    GeocodingService geocodingService,
                                    AlgorithmTuning tuning,
                                    PipelineMetrics metrics) {
        this.params = params;
        this.stages = stages;
        this.geocodingService = geocodingService;
        this.metrics = metrics == null ? PipelineMetrics.NOOP : metrics;
    }

    public static FrequentPlacesPipeline withStages(Params params, StageBundle stages) {
        return new FrequentPlacesPipeline(params, stages, null);
    }

    public static FrequentPlacesPipeline forVehicle(VehicleProfile profile) {
        return new FrequentPlacesPipeline(profile.toParams(), null);
    }

    public static FrequentPlacesPipeline forVehicle(VehicleProfile profile,
                                                     GeocodingService geocodingService) {
        return new FrequentPlacesPipeline(profile.toParams(), geocodingService);
    }

    public Params getParams() {
        return params;
    }

    public StageBundle getStages() {
        return stages;
    }

    public GeocodingService getGeocodingService() {
        return geocodingService;
    }

    public Result runTrack(DeviceTrack track) {
        return run(track == null ? List.of() : track.toGpsPoints(), null);
    }

    public Result run(List<GpsPoint> rawPoints) {
        return run(rawPoints, null);
    }

    public Result run(List<GpsPoint> rawPoints, String deviceId) {
        String runId = UUID.randomUUID().toString();
        MDC.put("pipelineRunId", runId);
        if (deviceId != null) {
            MDC.put("deviceId", deviceId);
        }
        try {
            return runInternal(rawPoints, runId, deviceId);
        } finally {
            MDC.remove("pipelineRunId");
            MDC.remove("deviceId");
        }
    }

    private Result runInternal(List<GpsPoint> rawPoints, String runId, String deviceId) {
        int rawCount = rawPoints == null ? 0 : rawPoints.size();

        var accuracyResult = timedFilter("accuracy", rawCount,
                () -> stages.accuracyFilter().filter(rawPoints));
        List<GpsPoint> accuracyFiltered = accuracyResult.points();

        var speedResult = timedFilter("speed", accuracyFiltered.size(),
                () -> stages.speedFilter().filter(accuracyFiltered));

        var driftResult = timedFilter("drift", speedResult.points().size(),
                () -> stages.driftFilter().filter(speedResult.points()));
        List<GpsPoint> cleaned = driftResult.points();

        List<GpsPoint> smoothed = timedStage("kalman", cleaned.size(), () -> {
            List<GpsPoint> out = stages.smoother().smooth(cleaned);
            metrics.recordStage("kalman", 0, PipelineMetrics.StageStats.passthrough(out.size()));
            return out;
        });

        List<StayPoint> stayPoints = timedStage("stay_point", smoothed.size(), () -> {
            List<StayPoint> out = stages.stayDetector().detect(smoothed);
            if (metrics instanceof com.example.gps.pipeline.MicrometerPipelineMetrics mm) {
                mm.recordStayPoints(out.size());
            }
            metrics.recordStage("stay_point", 0,
                    PipelineMetrics.StageStats.of(smoothed.size(), out.size(), 0));
            return out;
        });

        List<FrequentLocation> locations = timedStage("dbscan", stayPoints.size(), () -> {
            List<FrequentLocation> out = stages.clusterer().cluster(stayPoints);
            if (metrics instanceof com.example.gps.pipeline.MicrometerPipelineMetrics mm) {
                mm.recordClusters(out.size());
            }
            metrics.recordStage("dbscan", 0,
                    PipelineMetrics.StageStats.of(stayPoints.size(), out.size(), 0));
            return out;
        });

        stages.enricher().enrich(locations);

        List<FrequentRoute> routes = timedStage("route", locations.size(), () -> {
            List<FrequentRoute> out =
                    stages.routeExtractor().extract(smoothed, stayPoints, locations);
            if (metrics instanceof com.example.gps.pipeline.MicrometerPipelineMetrics mm) {
                mm.recordRoutes(out.size());
            }
            metrics.recordStage("route", 0,
                    PipelineMetrics.StageStats.of(locations.size(), out.size(), 0));
            return out;
        });

        log.info("pipeline complete device={} raw={} stay={} loc={} route={}",
                deviceId, rawCount, stayPoints.size(), locations.size(), routes.size());

        return new Result(
                rawCount,
                accuracyResult.removedCount(), accuracyFiltered,
                speedResult.removedCount(),
                driftResult.removedCount(),
                cleaned,
                smoothed,
                stayPoints,
                locations,
                routes,
                runId);
    }

    private PointFilterStage.Result timedFilter(String stage, int inputCount,
                                                java.util.function.Supplier<PointFilterStage.Result> fn) {
        long t0 = System.currentTimeMillis();
        try {
            var result = fn.get();
            metrics.recordStage(stage, System.currentTimeMillis() - t0,
                    PipelineMetrics.StageStats.of(inputCount, result.points().size(), result.removedCount()));
            return result;
        } catch (RuntimeException ex) {
            metrics.recordError(stage);
            throw ex;
        }
    }

    private <T> T timedStage(String stage, int inputCount, java.util.function.Supplier<T> fn) {
        long t0 = System.currentTimeMillis();
        try {
            T result = fn.get();
            return result;
        } catch (RuntimeException ex) {
            metrics.recordError(stage);
            throw ex;
        } finally {
            // duration recorded inside stage-specific blocks where output size known
            log.debug("stage {} ms={}", stage, System.currentTimeMillis() - t0);
        }
    }
}

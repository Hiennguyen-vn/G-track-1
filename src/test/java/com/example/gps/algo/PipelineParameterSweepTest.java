package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.pipeline.DefaultPipelineStages;
import com.example.gps.service.FrequentPlacesPipeline;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Harness sweep tham so — dam bao pipeline khong crash voi cac combo hop le.
 */
class PipelineParameterSweepTest {

    @Test
    void sweepStayAndClusterParams() {
        List<GpsPoint> pts = buildSampleTrack();
        double[] spDist = {60.0, 80.0, 100.0};
        long[] spTime = {300L, 600L, 900L};
        double[] eps = {80.0, 100.0, 120.0};

        for (double dist : spDist) {
            for (long time : spTime) {
                for (double e : eps) {
                    FrequentPlacesPipeline.Params params = new FrequentPlacesPipeline.Params(
                            5.0, 30.0, 0.01, 8.0, dist, time, e, 2, true);
                    assertDoesNotThrow(() -> new FrequentPlacesPipeline(params).run(pts));
                }
            }
        }
    }

    @Test
    void sweepWifiMergeThreshold() {
        List<GpsPoint> pts = buildSampleTrack();
        double[] thresholds = {0.7, 0.85, 0.95};
        for (double t : thresholds) {
            AlgorithmTuning tuning = new AlgorithmTuning(
                    12.0, 120.0, false, 5, 25.0, t, 2, 3, 200);
            var stages = DefaultPipelineStages.fromParams(
                    FrequentPlacesPipeline.Params.defaults(), tuning,
                    new NoopRouteMatcher(), null);
            assertDoesNotThrow(() ->
                    FrequentPlacesPipeline.withStages(FrequentPlacesPipeline.Params.defaults(), stages)
                            .run(pts));
        }
    }

    private List<GpsPoint> buildSampleTrack() {
        List<GpsPoint> pts = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            pts.add(point(21.0 + (i % 5) * 0.00001, 105.0, i * 60L));
        }
        for (int i = 0; i < 10; i++) {
            pts.add(point(21.05 + i * 0.001, 105.05, 3000 + i * 30L));
        }
        for (int i = 0; i < 40; i++) {
            pts.add(point(21.0 + (i % 5) * 0.00001, 105.0, 5000 + i * 60L));
        }
        return pts;
    }
}

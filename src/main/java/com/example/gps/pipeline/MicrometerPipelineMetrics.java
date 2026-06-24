package com.example.gps.pipeline;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.util.concurrent.TimeUnit;

/** Ghi metrics Micrometer cho tung stage pipeline. */
public class MicrometerPipelineMetrics implements PipelineMetrics {

    private final MeterRegistry registry;

    public MicrometerPipelineMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void recordStage(String stage, long durationMs, StageStats stats) {
        Timer.builder("gps.pipeline.stage.duration")
                .tag("stage", stage)
                .register(registry)
                .record(durationMs, TimeUnit.MILLISECONDS);

        registry.counter("gps.pipeline.stage.input", "stage", stage)
                .increment(stats.inputCount());
        registry.counter("gps.pipeline.stage.output", "stage", stage)
                .increment(stats.outputCount());
        if (stats.removedCount() > 0) {
            registry.counter("gps.pipeline.stage.removed", "stage", stage)
                    .increment(stats.removedCount());
        }
    }

    @Override
    public void recordError(String stage) {
        registry.counter("gps.pipeline.stage.errors", "stage", stage).increment();
    }

    public void recordStayPoints(int count) {
        registry.counter("gps.pipeline.stay_points").increment(count);
    }

    public void recordClusters(int count) {
        registry.counter("gps.pipeline.clusters").increment(count);
    }

    public void recordRoutes(int count) {
        registry.counter("gps.pipeline.routes").increment(count);
    }
}

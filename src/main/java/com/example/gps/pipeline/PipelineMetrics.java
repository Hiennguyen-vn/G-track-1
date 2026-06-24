package com.example.gps.pipeline;

/**
 * Metrics stage-level — Micrometer hoac noop.
 */
public interface PipelineMetrics {

    void recordStage(String stage, long durationMs, StageStats stats);

    void recordError(String stage);

    record StageStats(int inputCount, int outputCount, int removedCount) {
        public static StageStats of(int input, int output, int removed) {
            return new StageStats(input, output, removed);
        }

        public static StageStats passthrough(int count) {
            return new StageStats(count, count, 0);
        }
    }

    PipelineMetrics NOOP = new PipelineMetrics() {
        @Override
        public void recordStage(String stage, long durationMs, StageStats stats) { }

        @Override
        public void recordError(String stage) { }
    };
}

package com.example.gps.streaming;

/** Metrics cho session store — duplicate ingest, eviction, trim. */
public interface SessionStoreMetrics {

    void recordDuplicateIngest();

    void recordBufferTrim(int pointsRemoved);

    void recordSessionEvicted();

    SessionStoreMetrics NOOP = new SessionStoreMetrics() {
        @Override public void recordDuplicateIngest() { }
        @Override public void recordBufferTrim(int pointsRemoved) { }
        @Override public void recordSessionEvicted() { }
    };
}

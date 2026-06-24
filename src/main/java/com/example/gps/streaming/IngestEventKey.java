package com.example.gps.streaming;

import com.example.gps.model.GpsPoint;

import java.time.OffsetDateTime;
import java.util.Objects;

/** Khoa idempotency cho ingest: device + timestamp + toa do lam tron. */
public record IngestEventKey(String deviceId, long epochMillis, int latMicro, int lonMicro) {

    public static IngestEventKey from(String deviceId, GpsPoint point) {
        OffsetDateTime t = point.getThoiGian();
        long epoch = t == null ? 0L : t.toInstant().toEpochMilli();
        int latMicro = (int) Math.round(point.getViDo() * 1_000_000);
        int lonMicro = (int) Math.round(point.getKinhDo() * 1_000_000);
        return new IngestEventKey(deviceId, epoch, latMicro, lonMicro);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof IngestEventKey that)) {
            return false;
        }
        return epochMillis == that.epochMillis
                && latMicro == that.latMicro
                && lonMicro == that.lonMicro
                && Objects.equals(deviceId, that.deviceId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(deviceId, epochMillis, latMicro, lonMicro);
    }
}

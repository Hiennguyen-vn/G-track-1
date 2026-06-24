package com.example.gps.domain;

import com.example.gps.model.GpsPoint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Chia danh sach {@link GpsPoint} thanh cac {@link DeviceTrack} theo {@code MaDoiTuong}.
 */
public final class TrackPartitioner {

    private static final String UNKNOWN_DEVICE = "unknown";

    private TrackPartitioner() {
    }

    public static List<DeviceTrack> partition(List<GpsPoint> points) {
        if (points == null || points.isEmpty()) {
            return List.of();
        }

        Map<String, List<GpsPoint>> grouped = new LinkedHashMap<>();
        for (GpsPoint point : points) {
            String deviceId = Optional.ofNullable(point.getMaDoiTuong())
                    .filter(id -> !id.isBlank())
                    .orElse(UNKNOWN_DEVICE);
            grouped.computeIfAbsent(deviceId, k -> new ArrayList<>()).add(point);
        }

        return grouped.entrySet().stream()
                .map(e -> DeviceTrack.fromGpsPoints(e.getKey(), e.getValue()))
                .toList();
    }
}

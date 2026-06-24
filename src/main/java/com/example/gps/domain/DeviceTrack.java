package com.example.gps.domain;

import com.example.gps.model.GpsPoint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Mot track GPS thuoc mot device/session — don vi xu ly chuan cua pipeline.
 */
public record DeviceTrack(String deviceId, List<TrackObservation> observations) {

    public DeviceTrack {
        observations = observations == null ? List.of() : List.copyOf(observations);
    }

    public static DeviceTrack fromGpsPoints(String deviceId, List<GpsPoint> points) {
        if (points == null || points.isEmpty()) {
            return new DeviceTrack(deviceId, List.of());
        }
        List<GpsPoint> sorted = new ArrayList<>(points);
        sorted.sort(Comparator.comparing(GpsPoint::getThoiGian));
        List<TrackObservation> obs = sorted.stream()
                .map(TrackObservation::fromGpsPoint)
                .toList();
        return new DeviceTrack(deviceId, obs);
    }

    public List<GpsPoint> toGpsPoints() {
        return observations.stream()
                .map(TrackObservation::toGpsPoint)
                .toList();
    }

    public int size() {
        return observations.size();
    }
}

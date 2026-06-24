package com.example.gps.pipeline;

import com.example.gps.model.GpsPoint;

import java.util.List;

/**
 * Stage loc diem GPS (HDOP, speed, ...).
 */
public interface PointFilterStage {

    record Result(List<GpsPoint> points, int removedCount) {
    }

    Result filter(List<GpsPoint> input);
}

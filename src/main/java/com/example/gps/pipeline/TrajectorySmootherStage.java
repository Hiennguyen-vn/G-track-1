package com.example.gps.pipeline;

import com.example.gps.model.GpsPoint;

import java.util.List;

/**
 * Stage lam tron quy dao GPS (Kalman, IMM, ...).
 */
public interface TrajectorySmootherStage {

    List<GpsPoint> smooth(List<GpsPoint> input);
}

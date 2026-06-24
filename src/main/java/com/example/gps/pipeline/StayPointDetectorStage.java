package com.example.gps.pipeline;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;

import java.util.List;

/**
 * Stage phat hien diem dung tu quy dao da lam tron.
 */
public interface StayPointDetectorStage {

    List<StayPoint> detect(List<GpsPoint> smoothedPoints);
}

package com.example.gps.pipeline;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.StayPoint;

import java.util.List;

/**
 * Stage gom cum stay point thanh frequent locations.
 */
public interface PlaceClustererStage {

    List<FrequentLocation> cluster(List<StayPoint> stayPoints);
}

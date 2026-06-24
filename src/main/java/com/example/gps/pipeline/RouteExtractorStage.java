package com.example.gps.pipeline;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.FrequentRoute;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;

import java.util.List;

/**
 * Stage trich xuat tuyen duong thuong xuyen.
 */
public interface RouteExtractorStage {

    List<FrequentRoute> extract(List<GpsPoint> smoothedPoints,
                                List<StayPoint> stayPoints,
                                List<FrequentLocation> locations);
}

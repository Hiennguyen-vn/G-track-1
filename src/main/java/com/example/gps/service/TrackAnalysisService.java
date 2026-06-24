package com.example.gps.service;

import com.example.gps.domain.DeviceTrack;
import com.example.gps.domain.TrackPartitioner;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;

import java.util.List;

/**
 * Application service: phan tach track theo device va chay pipeline cho tung device.
 */
public class TrackAnalysisService {

    private final FrequentPlacesPipeline pipeline;

    public TrackAnalysisService(FrequentPlacesPipeline pipeline) {
        this.pipeline = pipeline;
    }

    public record DeviceResult(String deviceId, FrequentPlacesPipeline.Result result) {
    }

    public record DeviceSignalHealth(String deviceId,
                                     SignalHealthAnalyzer.Summary summary) {
    }

    /**
     * Phan tich toan bo diem GPS, tra ve ket qua rieng cho tung device.
     */
    public List<DeviceResult> analyzeAll(List<GpsPoint> points) {
        List<DeviceTrack> tracks = TrackPartitioner.partition(points);
        if (tracks.isEmpty()) {
            return List.of(new DeviceResult("unknown", pipeline.run(List.of())));
        }
        return tracks.stream()
                .map(track -> new DeviceResult(track.deviceId(), pipeline.runTrack(track)))
                .toList();
    }

    public DeviceSignalHealth analyzeSignalHealth(String deviceId, List<GpsPoint> points) {
        FrequentPlacesPipeline.Result result = pipeline.run(points, deviceId);
        SignalHealthAnalyzer.Summary summary =
                SignalHealthAnalyzer.analyze(points, result.stayPoints());
        return new DeviceSignalHealth(deviceId, summary);
    }

    public SignalHealthAnalyzer.Summary analyzeSignalHealth(List<GpsPoint> points) {
        List<StayPoint> stays = pipeline.run(points).stayPoints();
        return SignalHealthAnalyzer.analyze(points, stays);
    }
}

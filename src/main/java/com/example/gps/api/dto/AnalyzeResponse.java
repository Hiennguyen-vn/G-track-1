package com.example.gps.api.dto;

import com.example.gps.service.TrackAnalysisService;

import java.util.List;

/**
 * Phan hoi API khi phan tich mot hoac nhieu device track.
 */
public record AnalyzeResponse(
        int deviceCount,
        List<DevicePipelineResponse> devices) {

    public static AnalyzeResponse from(List<TrackAnalysisService.DeviceResult> results) {
        List<DevicePipelineResponse> devices = results.stream()
                .map(r -> DevicePipelineResponse.from(
                        r.deviceId(),
                        r.result(),
                        com.example.gps.service.SignalHealthAnalyzer.analyze(
                                r.result().smoothed(), r.result().stayPoints())))
                .toList();
        return new AnalyzeResponse(devices.size(), devices);
    }

    /** Lay ket qua device dau tien — tien cho single-device clients. */
    public DevicePipelineResponse firstDevice() {
        return devices.isEmpty() ? null : devices.get(0);
    }
}

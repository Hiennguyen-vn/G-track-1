package com.example.gps.api.dto;

import com.example.gps.service.StreamingIngestService;

/**
 * Phan hoi endpoint quan sat signal health theo device.
 */
public record DeviceSignalHealthResponse(
        SignalHealthDto signalHealth,
        int bufferSize,
        int incrementalStayPointCount,
        boolean hasActiveCluster) {

    public static DeviceSignalHealthResponse from(StreamingIngestService.DeviceSignalHealthSnapshot snapshot) {
        return new DeviceSignalHealthResponse(
                SignalHealthDto.from(snapshot.deviceId(), snapshot.summary()),
                snapshot.bufferSize(),
                snapshot.incrementalStayPointCount(),
                snapshot.hasActiveCluster());
    }
}

package com.example.gps.api.dto;

import com.example.gps.service.StreamingIngestService;

public record SessionStateResponse(
        String deviceId,
        String vehicleProfile,
        int bufferSize,
        int totalIngested,
        int incrementalStayPointCount,
        int activeClusterSize,
        boolean hasActiveCluster,
        int recomputeCount,
        String lastIngestTime,
        long duplicateIngests,
        SignalHealthDto signalHealth) {

    public static SessionStateResponse from(StreamingIngestService.SessionSnapshot snapshot,
                                            SignalHealthDto signalHealth) {
        return new SessionStateResponse(
                snapshot.deviceId(),
                snapshot.vehicleProfile(),
                snapshot.bufferSize(),
                snapshot.totalIngested(),
                snapshot.incrementalStayPointCount(),
                snapshot.activeClusterSize(),
                snapshot.hasActiveCluster(),
                snapshot.recomputeCount(),
                snapshot.lastIngestTime(),
                snapshot.duplicateIngests(),
                signalHealth);
    }
}

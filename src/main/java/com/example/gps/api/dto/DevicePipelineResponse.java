package com.example.gps.api.dto;

import com.example.gps.service.FrequentPlacesPipeline;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Ket qua pipeline cho mot device/session cu the.
 */
public record DevicePipelineResponse(
        String deviceId,
        int rawCount,
        int accuracyRemoved,
        int speedRemoved,
        int stayPointCount,
        int frequentLocationCount,
        int frequentRouteCount,
        SignalHealthDto signalHealth,
        List<StayPointDto> stayPoints,
        List<FrequentLocationDto> frequentLocations,
        List<FrequentRouteDto> frequentRoutes) {

    public static DevicePipelineResponse from(String deviceId,
                                              FrequentPlacesPipeline.Result r,
                                              com.example.gps.service.SignalHealthAnalyzer.Summary signalHealth) {
        List<StayPointDto> stayDtos = r.stayPoints().stream()
                .map(StayPointDto::from)
                .collect(Collectors.toList());

        List<FrequentLocationDto> locDtos = r.locations().stream()
                .map(FrequentLocationDto::from)
                .collect(Collectors.toList());

        List<FrequentRouteDto> routeDtos = r.routes().stream()
                .map(FrequentRouteDto::from)
                .collect(Collectors.toList());

        return new DevicePipelineResponse(
                deviceId,
                r.rawCount(),
                r.accuracyRemoved(),
                r.speedRemoved(),
                r.stayPoints().size(),
                r.locations().size(),
                r.routes().size(),
                SignalHealthDto.from(deviceId, signalHealth),
                stayDtos,
                locDtos,
                routeDtos);
    }

    public static DevicePipelineResponse from(String deviceId, FrequentPlacesPipeline.Result r) {
        return from(deviceId, r, null);
    }
}

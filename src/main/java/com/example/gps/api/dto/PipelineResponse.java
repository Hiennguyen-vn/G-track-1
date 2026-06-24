package com.example.gps.api.dto;

import com.example.gps.service.FrequentPlacesPipeline;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Phan hoi API: tom tat cac buoc loc + danh sach dia diem thuong den + tuyen duong thuong xuyen.
 */
public record PipelineResponse(
        int rawCount,
        int accuracyRemoved,
        int speedRemoved,
        int stayPointCount,
        int frequentLocationCount,
        int frequentRouteCount,
        List<StayPointDto> stayPoints,
        List<FrequentLocationDto> frequentLocations,
        List<FrequentRouteDto> frequentRoutes) {

    public static PipelineResponse from(FrequentPlacesPipeline.Result r) {
        List<StayPointDto> stayDtos = r.stayPoints().stream()
                .map(StayPointDto::from)
                .collect(Collectors.toList());

        List<FrequentLocationDto> locDtos = r.locations().stream()
                .map(FrequentLocationDto::from)
                .collect(Collectors.toList());

        List<FrequentRouteDto> routeDtos = r.routes().stream()
                .map(FrequentRouteDto::from)
                .collect(Collectors.toList());

        return new PipelineResponse(
                r.rawCount(),
                r.accuracyRemoved(),
                r.speedRemoved(),
                r.stayPoints().size(),
                r.locations().size(),
                r.routes().size(),
                stayDtos,
                locDtos,
                routeDtos);
    }
}

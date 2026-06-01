package com.example.gps.api.dto;

import com.example.gps.service.FrequentPlacesPipeline;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Phan hoi API: tom tat cac buoc loc + danh sach dia diem thuong den.
 */
public record PipelineResponse(
        int rawCount,
        int accuracyRemoved,
        int speedRemoved,
        int stayPointCount,
        int frequentLocationCount,
        List<FrequentLocationDto> frequentLocations) {

    public static PipelineResponse from(FrequentPlacesPipeline.Result r) {
        List<FrequentLocationDto> dtos = r.locations().stream()
                .map(FrequentLocationDto::from)
                .collect(Collectors.toList());
        return new PipelineResponse(
                r.rawCount(),
                r.accuracyRemoved(),
                r.speedRemoved(),
                r.stayPoints().size(),
                r.locations().size(),
                dtos);
    }
}

package com.example.gps.api.dto;

import com.example.gps.model.FrequentLocation;

import java.time.OffsetDateTime;

/**
 * Ban rut gon cua {@link FrequentLocation} de tra ve qua API (khong kem danh
 * sach diem dung thanh vien de JSON gon nhe).
 */
public record FrequentLocationDto(
        int clusterId,
        double lat,
        double lon,
        int visitCount,
        long totalDwellMinutes,
        OffsetDateTime firstSeen,
        OffsetDateTime lastSeen,
        String label) {

    public static FrequentLocationDto from(FrequentLocation loc) {
        return new FrequentLocationDto(
                loc.getClusterId(),
                loc.getLat(),
                loc.getLon(),
                loc.getVisitCount(),
                loc.getTotalDwellMinutes(),
                loc.getFirstSeen(),
                loc.getLastSeen(),
                loc.getLabel());
    }
}

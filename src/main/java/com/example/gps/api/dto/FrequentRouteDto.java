package com.example.gps.api.dto;

import com.example.gps.model.FrequentRoute;

import java.util.List;

/**
 * Ban rut gon cua {@link FrequentRoute} de tra ve qua API.
 *
 * <p>{@code path} la danh sach [[lat,lon], [lat,lon], ...] de Leaflet.js
 * ve polyline truc tiep ma khong can bien doi them.</p>
 */
public record FrequentRouteDto(
        int fromClusterId,
        int toClusterId,
        double fromLat,
        double fromLon,
        double toLat,
        double toLon,
        int frequency,
        int totalPathPoints,
        List<double[]> path,
        boolean mapMatched,
        double confidence,
        double radioContinuityScore) {

    public static FrequentRouteDto from(FrequentRoute route) {
        return new FrequentRouteDto(
                route.getFromClusterId(),
                route.getToClusterId(),
                route.getFromLat(),
                route.getFromLon(),
                route.getToLat(),
                route.getToLon(),
                route.getFrequency(),
                route.getTotalPathPoints(),
                route.getPath(),
                route.isMapMatched(),
                route.getConfidence(),
                route.getRadioContinuityScore());
    }
}

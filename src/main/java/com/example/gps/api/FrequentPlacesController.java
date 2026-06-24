package com.example.gps.api;

import com.example.gps.api.dto.AnalyzeResponse;
import com.example.gps.api.dto.StoredLocationDto;
import com.example.gps.api.dto.StoredRouteDto;
import com.example.gps.infra.persistence.TrackPersistence;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.service.AutoVehicleProfileDetector;
import com.example.gps.service.FrequentPlacesPipeline;
import com.example.gps.service.GeocodingService;
import com.example.gps.service.TrackAnalysisService;
import com.example.gps.service.TrackMaterializationService;
import com.example.gps.sim.SimulatedDataGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * REST API cho pipeline "Tim diem thuong den".
 */
@RestController
@RequestMapping("/api")
public class FrequentPlacesController {

    private final GeocodingService geocodingService;
    private final TrackPersistence trackPersistence;
    private final TrackMaterializationService materializationService;

    public FrequentPlacesController(GeocodingService geocodingService,
                                    TrackPersistence trackPersistence,
                                    TrackMaterializationService materializationService) {
        this.geocodingService = geocodingService;
        this.trackPersistence = trackPersistence;
        this.materializationService = materializationService;
    }

    @PostMapping("/frequent-places")
    public AnalyzeResponse analyze(
            @RequestBody List<GpsPoint> points,
            @RequestParam(name = "vehicleProfile",
                          defaultValue = "AUTO") VehicleProfile vehicleProfile,
            @RequestParam(name = "persist", defaultValue = "false") boolean persist) {

        FrequentPlacesPipeline pipeline = createPipeline(vehicleProfile, points);
        TrackAnalysisService analysisService = new TrackAnalysisService(pipeline);
        List<TrackAnalysisService.DeviceResult> results = analysisService.analyzeAll(points);

        if (persist) {
            if (!materializationService.isPersistenceEnabled()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Persistence chua duoc bat. Dat persistence.enabled=true va cau hinh datasource.");
            }
            materializationService.materializeAll(results, points, vehicleProfile.name());
        }

        return AnalyzeResponse.from(results);
    }

    @GetMapping("/demo")
    public AnalyzeResponse demo(
            @RequestParam(name = "days",           defaultValue = "7")         int days,
            @RequestParam(name = "seed",           defaultValue = "42")         long seed,
            @RequestParam(name = "vehicleProfile", defaultValue = "AUTO")      VehicleProfile vehicleProfile,
            @RequestParam(name = "persist",        defaultValue = "false")     boolean persist) {

        SimulatedDataGenerator generator = new SimulatedDataGenerator(seed);
        generator.setOutlierProbability(0.001);
        List<GpsPoint> simulated = generator.generate(LocalDate.of(2026, 4, 20), days);

        FrequentPlacesPipeline pipeline = createPipeline(vehicleProfile, simulated);
        TrackAnalysisService analysisService = new TrackAnalysisService(pipeline);
        List<TrackAnalysisService.DeviceResult> results = analysisService.analyzeAll(simulated);

        if (persist) {
            if (!materializationService.isPersistenceEnabled()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Persistence chua duoc bat. Dat persistence.enabled=true va cau hinh datasource.");
            }
            materializationService.materializeAll(results, simulated, vehicleProfile.name());
        }

        return AnalyzeResponse.from(results);
    }

    @GetMapping("/devices/{deviceId}/locations")
    public List<StoredLocationDto> getStoredLocations(@PathVariable String deviceId) {
        requirePersistence();
        return trackPersistence.findLocationsByDevice(deviceId).stream()
                .map(StoredLocationDto::from)
                .toList();
    }

    @GetMapping("/devices/{deviceId}/locations/nearby")
    public List<StoredLocationDto> getNearbyLocations(
            @PathVariable String deviceId,
            @RequestParam double lat,
            @RequestParam double lon,
            @RequestParam(name = "radiusM", defaultValue = "500") double radiusM) {
        requirePersistence();
        return trackPersistence.findNearbyLocations(deviceId, lat, lon, radiusM).stream()
                .map(StoredLocationDto::from)
                .toList();
    }

    @GetMapping("/devices/{deviceId}/routes")
    public List<StoredRouteDto> getStoredRoutes(@PathVariable String deviceId) {
        requirePersistence();
        return trackPersistence.findRoutesByDevice(deviceId).stream()
                .map(StoredRouteDto::from)
                .toList();
    }

    private void requirePersistence() {
        if (!trackPersistence.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Persistence chua duoc bat hoac chua ket noi database.");
        }
    }

    private FrequentPlacesPipeline createPipeline(VehicleProfile vehicleProfile, List<GpsPoint> points) {
        if (vehicleProfile == VehicleProfile.AUTO) {
            return new FrequentPlacesPipeline(
                    AutoVehicleProfileDetector.detectParams(points),
                    geocodingService);
        }
        return FrequentPlacesPipeline.forVehicle(vehicleProfile, geocodingService);
    }
}

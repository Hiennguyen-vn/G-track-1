package com.example.gps.api;

import com.example.gps.api.dto.DevicePipelineResponse;
import com.example.gps.api.dto.DeviceSignalHealthResponse;
import com.example.gps.api.dto.IngestResponse;
import com.example.gps.api.dto.SignalHealthDto;
import com.example.gps.api.dto.SessionStateResponse;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.VehicleProfile;
import com.example.gps.service.StreamingIngestService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * REST API cho ingest streaming theo thoi gian thuc.
 */
@RestController
@RequestMapping("/api/stream")
@ConditionalOnProperty(name = "streaming.enabled", havingValue = "true", matchIfMissing = true)
public class StreamingController {

    private final StreamingIngestService streamingService;

    public StreamingController(StreamingIngestService streamingService) {
        this.streamingService = streamingService;
    }

    @PostMapping("/devices/{deviceId}/ingest")
    public IngestResponse ingestPoint(
            @PathVariable String deviceId,
            @RequestBody GpsPoint point,
            @RequestParam(name = "vehicleProfile",
                          defaultValue = "MAC_DINH") VehicleProfile vehicleProfile) {
        return IngestResponse.from(streamingService.ingestPoint(deviceId, point, vehicleProfile));
    }

    @PostMapping("/devices/{deviceId}/ingest/batch")
    public IngestResponse ingestBatch(
            @PathVariable String deviceId,
            @RequestBody List<GpsPoint> points,
            @RequestParam(name = "vehicleProfile",
                          defaultValue = "MAC_DINH") VehicleProfile vehicleProfile) {
        return IngestResponse.from(streamingService.ingestBatch(deviceId, points, vehicleProfile));
    }

    @GetMapping("/devices/{deviceId}/state")
    public SessionStateResponse getState(@PathVariable String deviceId) {
        StreamingIngestService.SessionSnapshot snapshot = streamingService.getSessionSnapshot(deviceId);
        if (snapshot == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Khong tim thay session cho device: " + deviceId);
        }
        StreamingIngestService.DeviceSignalHealthSnapshot signal = streamingService.getSignalHealth(deviceId);
        return SessionStateResponse.from(snapshot,
                signal == null ? null : SignalHealthDto.from(deviceId, signal.summary()));
    }

    @GetMapping("/devices/{deviceId}/signal-health")
    public DeviceSignalHealthResponse getSignalHealth(@PathVariable String deviceId) {
        StreamingIngestService.DeviceSignalHealthSnapshot snapshot = streamingService.getSignalHealth(deviceId);
        if (snapshot == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Khong tim thay session cho device: " + deviceId);
        }
        return DeviceSignalHealthResponse.from(snapshot);
    }

    @GetMapping("/devices")
    public List<String> listActiveDevices() {
        return streamingService.activeDevices();
    }

    @PostMapping("/devices/{deviceId}/recompute")
    public DevicePipelineResponse recompute(
            @PathVariable String deviceId,
            @RequestParam(name = "persist", defaultValue = "false") boolean persist) {
        try {
            return streamingService.recompute(deviceId, persist);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        }
    }

    @DeleteMapping("/devices/{deviceId}")
    public void clearSession(@PathVariable String deviceId) {
        streamingService.clearSession(deviceId);
    }
}

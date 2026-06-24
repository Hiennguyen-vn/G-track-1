package com.example.gps.config;

import com.example.gps.service.GeocodingService;
import com.example.gps.service.StreamingIngestService;
import com.example.gps.service.TrackMaterializationService;
import com.example.gps.streaming.InMemoryTrackSessionStore;
import com.example.gps.streaming.TrackSessionStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StreamingConfig {

    @Bean
    @ConditionalOnProperty(name = "streaming.enabled", havingValue = "true", matchIfMissing = true)
    public TrackSessionStore trackSessionStore(
            @Value("${streaming.max-buffer-points:50000}") int maxBufferPoints,
            @Value("${streaming.session-ttl-hours:24}") int sessionTtlHours) {
        return new InMemoryTrackSessionStore(
                maxBufferPoints,
                java.time.Duration.ofHours(sessionTtlHours),
                com.example.gps.streaming.SessionStoreMetrics.NOOP);
    }

    @Bean
    @ConditionalOnProperty(name = "streaming.enabled", havingValue = "true", matchIfMissing = true)
    public StreamingIngestService streamingIngestService(TrackSessionStore trackSessionStore,
                                                         GeocodingService geocodingService,
                                                         TrackMaterializationService materializationService) {
        return new StreamingIngestService(trackSessionStore, geocodingService, materializationService);
    }
}

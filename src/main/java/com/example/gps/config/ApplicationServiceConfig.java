package com.example.gps.config;

import com.example.gps.infra.persistence.TrackPersistence;
import com.example.gps.service.TrackMaterializationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApplicationServiceConfig {

    @Bean
    public TrackMaterializationService trackMaterializationService(TrackPersistence trackPersistence) {
        return new TrackMaterializationService(trackPersistence);
    }
}

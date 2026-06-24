package com.example.gps.config;

import com.example.gps.service.GeocodingService;
import com.example.gps.service.GoogleMapsGeocodingService;
import com.example.gps.service.NoopGeocodingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cau hinh Spring cho {@link GeocodingService}.
 *
 * <p>Tach viec chon implementation ra khoi Controller, tuan theo nguyen tac
 * Dependency Inversion: Controller chi phu thuoc vao interface, khong biet
 * chi tiet cua Google Maps hay Noop service.</p>
 *
 * <p>Kich hoat: dat {@code geocoding.enabled=true} va {@code google.maps.api-key}
 * trong {@code application.properties}. Neu thieu hoac disabled, su dung
 * {@link NoopGeocodingService} tra ve null, pipeline van chay binh thuong.</p>
 */
@Configuration
public class GeocodingConfig {

    /**
     * Tao GeocodingService phu hop dua tren cau hinh.
     *
     * @param enabled true neu geocoding duoc bat ({@code geocoding.enabled})
     * @param apiKey  Google Maps API Key ({@code google.maps.api-key})
     * @return GoogleMapsGeocodingService neu du dieu kien, NoopGeocodingService neu khong
     */
    @Bean
    public GeocodingService geocodingService(
            @Value("${geocoding.enabled:false}") boolean enabled,
            @Value("${google.maps.api-key:}") String apiKey) {

        if (enabled && apiKey != null && !apiKey.isBlank()) {
            return new GoogleMapsGeocodingService(apiKey);
        }
        return new NoopGeocodingService();
    }
}

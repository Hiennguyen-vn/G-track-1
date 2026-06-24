package com.example.gps.service;

/**
 * Implementation du phong cua {@link GeocodingService}: khong lam gi ca.
 *
 * <p>Duoc su dung khi:</p>
 * <ul>
 *   <li>Khong cau hinh Google Maps API Key ({@code google.maps.api-key} trong khi)</li>
 *   <li>Geocoding bi tat ({@code geocoding.enabled=false})</li>
 *   <li>Moi truong kiem thu / CI (khong muon goi API ngoai)</li>
 * </ul>
 *
 * <p>Tra ve {@code null} cho moi yeu cau → pipeline xu ly binh thuong,
 * {@code FrequentLocation.label} se la {@code null}.</p>
 */
public class NoopGeocodingService implements GeocodingService {

    @Override
    public String reverseGeocode(double lat, double lon) {
        return null; // Khong co geocoding, giu label = null
    }
}

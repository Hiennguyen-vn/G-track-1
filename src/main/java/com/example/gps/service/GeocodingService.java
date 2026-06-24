package com.example.gps.service;

/**
 * Interface truu tuong hoa dich vu Reverse Geocoding.
 *
 * <p>Reverse Geocoding: chuyen toa do (lat, lon) → ten dia danh (dia chi, ten khu vuc).</p>
 *
 * <p>Hai implementation co san:</p>
 * <ul>
 *   <li>{@link GoogleMapsGeocodingService} — goi Google Maps Geocoding API (can API Key)</li>
 *   <li>{@link NoopGeocodingService} — khong lam gi, tra ve {@code null} (fallback)</li>
 * </ul>
 */
public interface GeocodingService {

    /**
     * Lay ten dia danh/dia chi tu toa do WGS84.
     *
     * @param lat vi do (latitude)
     * @param lon kinh do (longitude)
     * @return ten dia danh (vi du: "67 P. Nguyen Du, Hai Ba Trung, Ha Noi"),
     *         hoac {@code null} neu khong the lay duoc (khong co ket noi, khong co key,
     *         rate limit, toa do khong xac dinh...)
     */
    String reverseGeocode(double lat, double lon);
}

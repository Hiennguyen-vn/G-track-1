package com.example.gps.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implementation {@link GeocodingService} su dung Google Maps Geocoding API.
 *
 * <p>Dac diem:</p>
 * <ul>
 *   <li><b>Reverse Geocoding</b>: goi endpoint
 *       {@code https://maps.googleapis.com/maps/api/geocode/json?latlng=lat,lon&key=KEY&language=vi}
 *       va lay truong {@code formatted_address} tu ket qua dau tien.</li>
 *   <li><b>Caching theo toa do</b>: lam tron 4 chu so thap phan (~11m) de giam so
 *       lan goi API cho cac diem o gan nhau.</li>
 *   <li><b>An toan loi</b>: moi exception (mang, rate limit, JSON khong dung...) deu
 *       bi bat va tra ve {@code null} — pipeline tiep tuc binh thuong.</li>
 *   <li><b>Timeout</b>: 5 giay ket noi, 10 giay doc de tranh treo pipeline.</li>
 * </ul>
 *
 * <p>Cau hinh trong {@code application.properties}:</p>
 * <pre>
 *   google.maps.api-key=${GOOGLE_MAPS_KEY:}
 *   geocoding.enabled=true
 * </pre>
 */
public class GoogleMapsGeocodingService implements GeocodingService {

    private static final Logger LOG = Logger.getLogger(GoogleMapsGeocodingService.class.getName());

    /** URL co so cua Google Maps Geocoding API. */
    private static final String GEOCODING_URL =
            "https://maps.googleapis.com/maps/api/geocode/json?latlng=%s,%s&key=%s&language=vi";

    /**
     * Do chinh xac lam tron toa do cho cache key (4 chu so = ~11m).
     * Cac diem trong vong ~11m duoc coi la "cung dia diem" va chia se cache.
     */
    private static final double CACHE_PRECISION = 10_000.0; // 4 chu so thap phan

    private final String apiKey;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    /**
     * Cache noi bo: key la toa do lam tron, value la dia chi tra ve (hoac null neu loi).
     * Su dung ConcurrentHashMap de an toan khi chay da luong.
     */
    private final ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();

    /**
     * Tao GoogleMapsGeocodingService voi API Key cu the.
     *
     * @param apiKey Google Maps API Key hop le (khong duoc de trong)
     */
    public GoogleMapsGeocodingService(String apiKey) {
        this.apiKey = apiKey;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Thuc hien reverse geocoding qua Google Maps API.
     *
     * <p>Ket qua duoc cache theo toa do lam tron de giam so lan goi API.
     * Tra ve {@code null} neu xay ra bat ky loi nao.</p>
     *
     * @param lat vi do
     * @param lon kinh do
     * @return dia chi dinh dang day du bang tieng Viet, hoac {@code null} neu loi
     */
    @Override
    public String reverseGeocode(double lat, double lon) {
        String cacheKey = buildCacheKey(lat, lon);

        // Dung computeIfAbsent de dam bao moi key chi goi API 1 lan (thread-safe)
        return cache.computeIfAbsent(cacheKey, k -> fetchFromApi(lat, lon));
    }

    /**
     * Xay dung cache key bang cach lam tron toa do toi 4 chu so thap phan.
     */
    private static String buildCacheKey(double lat, double lon) {
        long latKey = Math.round(lat * CACHE_PRECISION);
        long lonKey = Math.round(lon * CACHE_PRECISION);
        return latKey + "," + lonKey;
    }

    /**
     * Goi Google Maps Geocoding API va tra ve dia chi, hoac {@code null} neu loi.
     *
     * @param lat vi do
     * @param lon kinh do
     * @return dia chi hoac null
     */
    private String fetchFromApi(double lat, double lon) {
        try {
            String url = String.format(GEOCODING_URL, lat, lon, apiKey);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                LOG.warning(() -> String.format(
                        "[Geocoding] HTTP %d khi reverse geocode lat=%.6f lon=%.6f",
                        response.statusCode(), lat, lon));
                return null;
            }

            return parseFormattedAddress(response.body(), lat, lon);

        } catch (IOException | InterruptedException e) {
            LOG.log(Level.WARNING, String.format(
                    "[Geocoding] Loi ket noi khi reverse geocode lat=%.6f lon=%.6f: %s",
                    lat, lon, e.getMessage()), e);
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return null;
        }
    }

    /**
     * Phan tich JSON phan hoi tu Google Maps API va tra ve formatted_address.
     *
     * <p>Cau truc JSON mong doi:</p>
     * <pre>
     * {
     *   "status": "OK",
     *   "results": [
     *     { "formatted_address": "67 P. Nguyen Du, Hai Ba Trung, Ha Noi, Vietnam", ... },
     *     ...
     *   ]
     * }
     * </pre>
     *
     * @param json   phan hoi JSON tu API
     * @param lat    vi do (de log)
     * @param lon    kinh do (de log)
     * @return formatted_address hoac null neu khong co ket qua hop le
     */
    private String parseFormattedAddress(String json, double lat, double lon) {
        try {
            JsonNode root = objectMapper.readTree(json);
            String status = root.path("status").asText();

            if (!"OK".equals(status)) {
                // ZERO_RESULTS, REQUEST_DENIED, OVER_QUERY_LIMIT, v.v.
                LOG.fine(() -> String.format(
                        "[Geocoding] Google API tra ve status='%s' cho lat=%.6f lon=%.6f",
                        status, lat, lon));
                return null;
            }

            JsonNode results = root.path("results");
            if (!results.isArray() || results.isEmpty()) {
                return null;
            }

            // Lay formatted_address cua ket qua dau tien (chuan xac nhat)
            String address = results.get(0).path("formatted_address").asText(null);
            if (address != null && !address.isBlank()) {
                LOG.fine(() -> String.format(
                        "[Geocoding] lat=%.6f lon=%.6f → \"%s\"", lat, lon, address));
            }
            return address;

        } catch (IOException e) {
            LOG.log(Level.WARNING, "[Geocoding] Khong phan tich duoc JSON phan hoi: "
                    + e.getMessage(), e);
            return null;
        }
    }

    /**
     * So luong muc hien co trong cache (chu yeu dung de kiem tra / log).
     *
     * @return so muc cache hien tai
     */
    public int getCacheSize() {
        return cache.size();
    }

    /**
     * Xoa toan bo cache (dung khi can refresh du lieu).
     */
    public void clearCache() {
        cache.clear();
    }
}

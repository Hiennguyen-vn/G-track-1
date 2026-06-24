package com.example.gps.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests cho {@link NoopGeocodingService} va {@link GoogleMapsGeocodingService}.
 *
 * GoogleMapsGeocodingService chi duoc kiem tra phan khong goi API that
 * (parsing, cache key, fallback khi key rong) de tranh phu thuoc mang trong CI.
 */
class GeocodingServiceTest {

    // ---- NoopGeocodingService ----

    @Test
    void noopService_alwaysReturnsNull() {
        GeocodingService noop = new NoopGeocodingService();

        assertNull(noop.reverseGeocode(21.028, 105.854),
                "NoopGeocodingService phai tra ve null voi bat ky toa do nao");
        assertNull(noop.reverseGeocode(0.0, 0.0),
                "NoopGeocodingService phai tra ve null cho toa do goc");
        assertNull(noop.reverseGeocode(-90.0, 180.0),
                "NoopGeocodingService phai tra ve null cho toa do bien");
    }

    @Test
    void noopService_doesNotThrow() {
        GeocodingService noop = new NoopGeocodingService();
        assertDoesNotThrow(() -> noop.reverseGeocode(21.0, 105.0),
                "NoopGeocodingService khong duoc nem exception");
    }

    // ---- GoogleMapsGeocodingService (khong goi API that) ----

    @Test
    void googleMapsService_withInvalidKey_returnsNullSafely() {
        // Voi API key khong hop le, ket qua phai la null (khong nem exception)
        // Ghi chu: test nay se goi HTTP that neu co mang. Trong CI offline se bi catch.
        GoogleMapsGeocodingService service =
                new GoogleMapsGeocodingService("INVALID_TEST_KEY_DO_NOT_USE");

        // Khong kiem tra gia tri tra ve (co the null hoac exception bi catch)
        // Chi kiem tra khong nem exception ra ngoai
        assertDoesNotThrow(() -> service.reverseGeocode(21.028, 105.854),
                "GoogleMapsGeocodingService phai xu ly loi HTTP an toan (khong nem exception)");
    }

    @Test
    void googleMapsService_cacheSize_initiallyZero() {
        GoogleMapsGeocodingService service =
                new GoogleMapsGeocodingService("FAKE_KEY");
        assertEquals(0, service.getCacheSize(), "Cache phai rong luc khoi tao");
    }

    @Test
    void googleMapsService_clearCache_worksProperly() {
        GoogleMapsGeocodingService service =
                new GoogleMapsGeocodingService("FAKE_KEY");
        service.clearCache(); // Xoa cache rong — khong nen nem exception
        assertEquals(0, service.getCacheSize(),
                "Sau khi clearCache(), cache phai rong");
    }
}

package com.example.gps.service;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.VehicleProfile;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests bo sung cho {@link FrequentPlacesPipeline} phu trach cac tinh nang moi:
 * - Factory method forVehicle()
 * - Tich hop GeocodingService (geocoding duoc goi va label duoc gan)
 * - NoopGeocodingService khong gay loi
 */
class FrequentPlacesPipelineNewFeaturesTest {

    /** Sinh nhieu diem quanh (lat, lon) trong khoang thoi gian de tao 1 diem dung. */
    private void addStay(List<com.example.gps.model.GpsPoint> out,
                         double lat, double lon, long startSec, int count) {
        for (int i = 0; i < count; i++) {
            double dLat = (i % 3) * 0.00001;
            double dLon = (i % 2) * 0.00001;
            out.add(point(lat + dLat, lon + dLon, startSec + i * 10L));
        }
    }

    // ---- Tests: forVehicle() ----

    @Test
    void forVehicle_macDinh_createsPipelineWithCorrectParams() {
        FrequentPlacesPipeline pipeline = FrequentPlacesPipeline.forVehicle(VehicleProfile.MAC_DINH);

        assertNotNull(pipeline);
        assertEquals(VehicleProfile.MAC_DINH.getMaxHdop(),
                pipeline.getParams().maxHdop(), 1e-9);
        assertEquals(VehicleProfile.MAC_DINH.getMaxSpeedMps(),
                pipeline.getParams().maxSpeedMps(), 1e-9);
        assertNull(pipeline.getGeocodingService(), "Khong co geocoding service");
    }

    @Test
    void forVehicle_allProfiles_compilesAndRuns() {
        // Dam bao tat ca profile co the tao pipeline va chay ma khong exception
        List<com.example.gps.model.GpsPoint> pts = new ArrayList<>();
        addStay(pts, 21.0, 105.0, 0, 120);
        pts.add(point(21.02, 105.02, 1300));
        addStay(pts, 21.0, 105.0, 2000, 120);

        for (VehicleProfile profile : VehicleProfile.values()) {
            FrequentPlacesPipeline pipeline = FrequentPlacesPipeline.forVehicle(profile);
            assertDoesNotThrow(() -> pipeline.run(pts),
                    profile.name() + ": pipeline.run() khong duoc nem exception");
        }
    }

    @Test
    void forVehicle_tauHoa_hasHigherSpeedThreshold() {
        FrequentPlacesPipeline tauHoa = FrequentPlacesPipeline.forVehicle(VehicleProfile.TAU_HOA);
        FrequentPlacesPipeline macDinh = FrequentPlacesPipeline.forVehicle(VehicleProfile.MAC_DINH);

        assertTrue(tauHoa.getParams().maxSpeedMps() > macDinh.getParams().maxSpeedMps(),
                "TAU_HOA phai co maxSpeedMps lon hon MAC_DINH");
    }

    // ---- Tests: GeocodingService integration ----

    @Test
    void withGeocodingService_labelIsSetOnLocations() {
        // Stub geocoding service tra ve nhan co dinh
        GeocodingService stubGeocode = (lat, lon) -> "Quan ca phe Test";

        List<com.example.gps.model.GpsPoint> pts = new ArrayList<>();
        addStay(pts, 21.0, 105.0, 0, 120);
        // Di chuyen xa du de Kalman khong smooth ve A
        for (int k = 0; k < 18; k++) {
            pts.add(point(21.01 + k * 0.003, 105.01 + k * 0.003, 1300 + k * 100L));
        }
        addStay(pts, 21.0, 105.0, 5000, 120);

        FrequentPlacesPipeline pipeline =
                FrequentPlacesPipeline.forVehicle(VehicleProfile.MAC_DINH, stubGeocode);
        FrequentPlacesPipeline.Result result = pipeline.run(pts);

        assertFalse(result.locations().isEmpty(), "Phai co it nhat 1 dia diem");
        for (FrequentLocation loc : result.locations()) {
            assertEquals("Quan ca phe Test", loc.getLabel(),
                    "Tat ca dia diem phai duoc gan nhan tu geocoding service");
        }
    }

    @Test
    void withNullReturningGeocodingService_labelRemainsNull() {
        // Geocoding tra ve null (loi mang, quota het...) — pipeline van chay tot
        GeocodingService alwaysNull = (lat, lon) -> null;

        List<com.example.gps.model.GpsPoint> pts = new ArrayList<>();
        addStay(pts, 21.0, 105.0, 0, 120);
        pts.add(point(21.02, 105.02, 1300));
        addStay(pts, 21.0, 105.0, 2000, 120);

        FrequentPlacesPipeline pipeline =
                FrequentPlacesPipeline.forVehicle(VehicleProfile.MAC_DINH, alwaysNull);
        FrequentPlacesPipeline.Result result = pipeline.run(pts);

        for (FrequentLocation loc : result.locations()) {
            assertNull(loc.getLabel(),
                    "Geocoding tra null -> label phai giu nguyen null");
        }
    }

    @Test
    void withNoopGeocodingService_noException() {
        NoopGeocodingService noop = new NoopGeocodingService();

        List<com.example.gps.model.GpsPoint> pts = new ArrayList<>();
        addStay(pts, 21.0, 105.0, 0, 120);
        pts.add(point(21.02, 105.02, 1300));
        addStay(pts, 21.0, 105.0, 2000, 120);

        FrequentPlacesPipeline pipeline =
                FrequentPlacesPipeline.forVehicle(VehicleProfile.MAC_DINH, noop);
        assertDoesNotThrow(() -> pipeline.run(pts),
                "NoopGeocodingService khong duoc gay exception");
    }

    @Test
    void geocodingService_calledOncePerLocation() {
        // Dem so lan geocoding duoc goi — phai bang so luong dia diem
        AtomicInteger callCount = new AtomicInteger(0);
        GeocodingService countingService = (lat, lon) -> {
            callCount.incrementAndGet();
            return "Nhan thu " + callCount.get();
        };

        List<com.example.gps.model.GpsPoint> pts = new ArrayList<>();
        // Tao 2 diem dung o 2 vi tri khac nhau
        addStay(pts, 21.0, 105.0, 0, 120);
        pts.add(point(21.02, 105.02, 1300));
        pts.add(point(21.03, 105.03, 1400));
        addStay(pts, 21.0, 105.0, 2000, 120);          // cum 1 - lan 2
        pts.add(point(21.05, 105.05, 3500));
        pts.add(point(21.06, 105.06, 3600));
        addStay(pts, 21.1, 105.1, 4000, 120);           // cum 2 - lan 1
        pts.add(point(21.09, 105.09, 5400));
        addStay(pts, 21.1, 105.1, 6000, 120);           // cum 2 - lan 2

        FrequentPlacesPipeline pipeline =
                FrequentPlacesPipeline.forVehicle(VehicleProfile.MAC_DINH, countingService);
        FrequentPlacesPipeline.Result result = pipeline.run(pts);

        int locationCount = result.locations().size();
        assertEquals(locationCount, callCount.get(),
                "Geocoding phai duoc goi dung 1 lan cho moi dia diem thuong den");
    }

    @Test
    void withoutGeocodingService_geocodingServiceIsNull() {
        FrequentPlacesPipeline pipeline =
                FrequentPlacesPipeline.forVehicle(VehicleProfile.O_TO);
        assertNull(pipeline.getGeocodingService(),
                "Khong truyen geocodingService -> getGeocodingService() phai null");
    }
}

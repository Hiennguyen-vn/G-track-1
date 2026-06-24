package com.example.gps;

import com.example.gps.model.GpsPoint;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Tien ich dung chung cho unit test: tao nhanh GpsPoint.
 */
public final class TestSupport {

    private TestSupport() {
    }

    /** Moc thoi gian goc cho cac test (UTC). */
    public static final OffsetDateTime T0 =
            OffsetDateTime.of(2026, 4, 20, 0, 0, 0, 0, ZoneOffset.UTC);

    /** Tao GpsPoint tai (lat, lon) o thoi diem T0 + offsetSeconds. */
    public static GpsPoint point(double lat, double lon, long offsetSeconds) {
        return point(lat, lon, offsetSeconds, null);
    }

    /** Tao GpsPoint kem HDOP. */
    public static GpsPoint point(double lat, double lon, long offsetSeconds, Double hdop) {
        GpsPoint p = new GpsPoint();
        p.setViDo(lat);
        p.setKinhDo(lon);
        p.setThoiGian(T0.plusSeconds(offsetSeconds));
        p.setMaDoiTuong("test-object");
        p.setHdop(hdop);
        return p;
    }

    /** Tao GpsPoint kem context WiFi / cell / TAC. */
    public static GpsPoint point(double lat, double lon, long offsetSeconds, Double hdop,
                                 String wifiJson, String maCell, String tac) {
        GpsPoint p = point(lat, lon, offsetSeconds, hdop);
        p.setDuLieuWifi(wifiJson);
        p.setMaCell(maCell);
        p.setTac(tac);
        return p;
    }
}

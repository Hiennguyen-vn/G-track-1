package com.example.gps.domain;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.WifiScanEntry;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Mot observation typed tren mot track — tach raw input khoi fused estimate.
 *
 * <p>Hien tai duoc map tu {@link GpsPoint}; sau nay co the nhan observation
 * rieng cho WiFi/Cell truoc khi fusion.</p>
 */
public record TrackObservation(
        OffsetDateTime timestamp,
        double lat,
        double lon,
        SensorSource primarySource,
        Double hdop,
        Double speedKmh,
        Double wifiAccuracyMeters,
        String cellId,
        String tac,
        List<WifiScanEntry> wifiScans,
        GpsPoint legacyPoint) {

    public static TrackObservation fromGpsPoint(GpsPoint point) {
        if (point == null) {
            throw new IllegalArgumentException("point must not be null");
        }
        List<WifiScanEntry> wifi = List.of();
        if (point.getDuLieuWifi() != null && !point.getDuLieuWifi().isBlank()) {
            wifi = com.example.gps.algo.WifiParser.parse(point.getDuLieuWifi());
        }
        return new TrackObservation(
                point.getThoiGian(),
                point.getViDo(),
                point.getKinhDo(),
                SensorSource.GPS,
                point.getHdop(),
                point.getVanTocRaw(),
                point.getSaiSoWifi(),
                point.getMaCell(),
                point.getTac(),
                wifi,
                point);
    }

    /** Chuyen ve {@link GpsPoint} de tai su dung cac stage hien co. */
    public GpsPoint toGpsPoint() {
        return legacyPoint;
    }
}

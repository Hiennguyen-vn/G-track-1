package com.example.gps.model;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Mot "diem dung" (stay point): khu vuc ma thiet bi luu lai trong mot khoang
 * thoi gian du dai. La ket qua cua thuat toan phat hien diem dung.
 */
public class StayPoint {

    /** Toa do trung tam (trung binh cac diem GPS trong diem dung). */
    private final double lat;
    private final double lon;

    /** Thoi diem bat dau va ket thuc luu tru. */
    private final OffsetDateTime arrival;
    private final OffsetDateTime departure;

    /** So ban ghi GPS gop thanh diem dung nay. */
    private final int numPoints;

    /**
     * Dau van tay WiFi tong hop tu cac ban quet WiFi trong khoang thoi gian dung.
     * Co the null neu khong co du lieu WiFi.
     */
    private final WifiFingerprint wifiFingerprint;

    /**
     * MaCell xuat hien nhieu nhat trong khoang thoi gian dung.
     * Co the null neu khong co du lieu cell.
     */
    private final String dominantMaCell;

    /**
     * TAC xuat hien nhieu nhat trong khoang thoi gian dung.
     * Co the null neu khong co du lieu cell/TAC.
     */
    private final String dominantTac;

    /** Diem tin cay [0,1] — duration, dispersion, HDOP, WiFi/cell. */
    private final double confidence;

    /** Diem chat luong tin hieu [0,1] — WiFi/cell/TAC on dinh den dau. */
    private final double signalQualityScore;

    /** Do phan tan toi da (m) cua cac diem GPS trong cum. */
    private final double dispersionMeters;

    /** Constructor tuong thich nguoc — khong co WiFi/Cell data. */
    public StayPoint(double lat, double lon,
                     OffsetDateTime arrival, OffsetDateTime departure, int numPoints) {
        this(lat, lon, arrival, departure, numPoints, null, null);
    }

    /** Constructor day du kem WiFi fingerprint va MaCell. */
    public StayPoint(double lat, double lon,
                     OffsetDateTime arrival, OffsetDateTime departure, int numPoints,
                     WifiFingerprint wifiFingerprint, String dominantMaCell) {
        this(lat, lon, arrival, departure, numPoints, wifiFingerprint, dominantMaCell, null, 0.5, -1.0);
    }

    /** Constructor day du kem confidence va dispersion. */
    public StayPoint(double lat, double lon,
                     OffsetDateTime arrival, OffsetDateTime departure, int numPoints,
                     WifiFingerprint wifiFingerprint, String dominantMaCell,
                     double confidence, double dispersionMeters) {
        this(lat, lon, arrival, departure, numPoints, wifiFingerprint, dominantMaCell,
                null, confidence, dispersionMeters);
    }

    /** Constructor day du kem WiFi/cell/TAC data va confidence. */
    public StayPoint(double lat, double lon,
                     OffsetDateTime arrival, OffsetDateTime departure, int numPoints,
                     WifiFingerprint wifiFingerprint, String dominantMaCell, String dominantTac,
                     double confidence, double dispersionMeters) {
        this(lat, lon, arrival, departure, numPoints, wifiFingerprint, dominantMaCell,
                dominantTac, confidence, 0.5, dispersionMeters);
    }

    /** Constructor day du kem quality score. */
    public StayPoint(double lat, double lon,
                     OffsetDateTime arrival, OffsetDateTime departure, int numPoints,
                     WifiFingerprint wifiFingerprint, String dominantMaCell, String dominantTac,
                     double confidence, double signalQualityScore, double dispersionMeters) {
        this.lat = lat;
        this.lon = lon;
        this.arrival = arrival;
        this.departure = departure;
        this.numPoints = numPoints;
        this.wifiFingerprint = wifiFingerprint;
        this.dominantMaCell = dominantMaCell;
        this.dominantTac = dominantTac;
        this.confidence = confidence;
        this.signalQualityScore = signalQualityScore;
        this.dispersionMeters = dispersionMeters;
    }

    public double getLat() {
        return lat;
    }

    public double getLon() {
        return lon;
    }

    public OffsetDateTime getArrival() {
        return arrival;
    }

    public OffsetDateTime getDeparture() {
        return departure;
    }

    public int getNumPoints() {
        return numPoints;
    }

    public WifiFingerprint getWifiFingerprint() {
        return wifiFingerprint;
    }

    public String getDominantMaCell() {
        return dominantMaCell;
    }

    public String getDominantTac() {
        return dominantTac;
    }

    public double getConfidence() {
        return confidence;
    }

    public double getSignalQualityScore() {
        return signalQualityScore;
    }

    public double getDispersionMeters() {
        return dispersionMeters;
    }

    /** Thoi gian luu tru tai diem dung. */
    public Duration getDwell() {
        return Duration.between(arrival, departure);
    }

    public long getDwellMinutes() {
        return getDwell().toMinutes();
    }

    @Override
    public String toString() {
        return String.format("StayPoint{lat=%.6f, lon=%.6f, arrival=%s, dwell=%d phut, points=%d%s%s%s}",
                lat, lon, arrival, getDwellMinutes(), numPoints,
                dominantMaCell != null ? ", cell=" + dominantMaCell : "",
                dominantTac != null ? ", tac=" + dominantTac : "",
                wifiFingerprint != null ? ", wifi=" + wifiFingerprint.size() + "MACs" : "");
    }
}

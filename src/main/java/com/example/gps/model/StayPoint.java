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

    public StayPoint(double lat, double lon,
                     OffsetDateTime arrival, OffsetDateTime departure, int numPoints) {
        this.lat = lat;
        this.lon = lon;
        this.arrival = arrival;
        this.departure = departure;
        this.numPoints = numPoints;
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

    /** Thoi gian luu tru tai diem dung. */
    public Duration getDwell() {
        return Duration.between(arrival, departure);
    }

    public long getDwellMinutes() {
        return getDwell().toMinutes();
    }

    @Override
    public String toString() {
        return String.format("StayPoint{lat=%.6f, lon=%.6f, arrival=%s, dwell=%d phut, points=%d}",
                lat, lon, arrival, getDwellMinutes(), numPoints);
    }
}

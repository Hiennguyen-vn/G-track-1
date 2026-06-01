package com.example.gps.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Mot "dia diem thuong den": ket qua gom cum cac diem dung (stay points) o
 * cung mot khu vuc. Moi cum = mot dia diem hay lui toi.
 */
public class FrequentLocation {

    private final int clusterId;

    /** Toa do dai dien (trung binh cac diem dung trong cum). */
    private final double lat;
    private final double lon;

    /** So lan ghe (so diem dung thuoc cum). */
    private final int visitCount;

    /** Tong thoi gian luu tru cong don (phut). */
    private final long totalDwellMinutes;

    private final OffsetDateTime firstSeen;
    private final OffsetDateTime lastSeen;

    /** Cac diem dung thanh vien (de tra cuu chi tiet neu can). */
    private final List<StayPoint> members;

    /** Nhan tuy chon (vi du dat ten qua reverse geocoding ben ngoai). */
    private String label;

    public FrequentLocation(int clusterId, double lat, double lon,
                            int visitCount, long totalDwellMinutes,
                            OffsetDateTime firstSeen, OffsetDateTime lastSeen,
                            List<StayPoint> members) {
        this.clusterId = clusterId;
        this.lat = lat;
        this.lon = lon;
        this.visitCount = visitCount;
        this.totalDwellMinutes = totalDwellMinutes;
        this.firstSeen = firstSeen;
        this.lastSeen = lastSeen;
        this.members = members;
    }

    public int getClusterId() {
        return clusterId;
    }

    public double getLat() {
        return lat;
    }

    public double getLon() {
        return lon;
    }

    public int getVisitCount() {
        return visitCount;
    }

    public long getTotalDwellMinutes() {
        return totalDwellMinutes;
    }

    public OffsetDateTime getFirstSeen() {
        return firstSeen;
    }

    public OffsetDateTime getLastSeen() {
        return lastSeen;
    }

    public List<StayPoint> getMembers() {
        return members;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return String.format(
                "FrequentLocation{#%d, lat=%.6f, lon=%.6f, soLanGhe=%d, tongThoiGian=%d phut%s}",
                clusterId, lat, lon, visitCount, totalDwellMinutes,
                label != null ? ", nhan='" + label + "'" : "");
    }
}

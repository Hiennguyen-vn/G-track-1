package com.example.gps.model;

import java.util.List;

/**
 * Mot "tuyen duong thuong xuyen": doan di chuyen giua hai dia diem thuong den
 * (cac cum DBSCAN) ma nguoi dung hay su dung.
 *
 * <p>Tuyen duong duoc xac dinh bang cap dia diem xuat phat va dich den.
 * {@code path} la danh sach cac toa do trung gian (GPS waypoints) theo
 * trinh tu thoi gian, dung de ve tren ban do.</p>
 *
 * <p>Vi du: Nha (cum #1) → Van phong (cum #2), di 18 lan, path gom 120 waypoints.</p>
 */
public class FrequentRoute {

    /** Id cum dia diem xuat phat (tham chieu toi {@link FrequentLocation#getClusterId()}). */
    private final int fromClusterId;

    /** Id cum dia diem dich den. */
    private final int toClusterId;

    /** Toa do trung tam diem xuat phat. */
    private final double fromLat;
    private final double fromLon;

    /** Toa do trung tam diem dich den. */
    private final double toLat;
    private final double toLon;

    /** So lan nguoi dung di tuyen duong nay (trong khoang thoi gian du lieu). */
    private final int frequency;

    /**
     * Danh sach waypoints theo trinh tu di chuyen, dung de ve polyline.
     * Moi phan tu la mang [lat, lon].
     *
     * <p>Vi du: path.get(0) = [21.02, 105.79] (diem bat dau),
     * path.get(last) = [21.05, 105.83] (diem ket thuc).</p>
     *
     * <p>Neu co nhieu lan di cung tuyen, path la tat ca cac GPS point cua lan
     * di cuoi cung (hoac lan di dai nhat) de co tuyen duong day du nhat.</p>
     */
    private final List<double[]> path;

    /**
     * Tong so GPS point tren tat ca cac lan di tuyen nay
     * (de tinh do tin cay: cang nhieu diem cang chinh xac).
     */
    private final int totalPathPoints;

    /** true neu path da duoc map-match len duong; false = raw GPS polyline. */
    private final boolean mapMatched;

    /** Diem tin cay route [0,1]. */
    private final double confidence;

    /** Diem lien tuc tin hieu [0,1] — do on dinh MaCell/TAC tren route. */
    private final double radioContinuityScore;

    public FrequentRoute(int fromClusterId, int toClusterId,
                         double fromLat, double fromLon,
                         double toLat, double toLon,
                         int frequency,
                         List<double[]> path,
                         int totalPathPoints) {
        this(fromClusterId, toClusterId, fromLat, fromLon, toLat, toLon,
                frequency, path, totalPathPoints, false, 0.5, 0.0);
    }

    public FrequentRoute(int fromClusterId, int toClusterId,
                         double fromLat, double fromLon,
                         double toLat, double toLon,
                         int frequency,
                         List<double[]> path,
                         int totalPathPoints,
                         boolean mapMatched,
        double confidence) {
        this(fromClusterId, toClusterId, fromLat, fromLon, toLat, toLon,
                frequency, path, totalPathPoints, mapMatched, confidence, 0.0);
    }

    public FrequentRoute(int fromClusterId, int toClusterId,
                         double fromLat, double fromLon,
                         double toLat, double toLon,
                         int frequency,
                         List<double[]> path,
                         int totalPathPoints,
                         boolean mapMatched,
                         double confidence,
                         double radioContinuityScore) {
        this.fromClusterId  = fromClusterId;
        this.toClusterId    = toClusterId;
        this.fromLat        = fromLat;
        this.fromLon        = fromLon;
        this.toLat          = toLat;
        this.toLon          = toLon;
        this.frequency      = frequency;
        this.path           = path;
        this.totalPathPoints = totalPathPoints;
        this.mapMatched     = mapMatched;
        this.confidence     = confidence;
        this.radioContinuityScore = radioContinuityScore;
    }

    public int    getFromClusterId()    { return fromClusterId; }
    public int    getToClusterId()      { return toClusterId; }
    public double getFromLat()          { return fromLat; }
    public double getFromLon()          { return fromLon; }
    public double getToLat()            { return toLat; }
    public double getToLon()            { return toLon; }
    public int    getFrequency()        { return frequency; }
    public List<double[]> getPath()     { return path; }
    public int    getTotalPathPoints()  { return totalPathPoints; }
    public boolean isMapMatched()         { return mapMatched; }
    public double getConfidence()         { return confidence; }
    public double getRadioContinuityScore() { return radioContinuityScore; }

    @Override
    public String toString() {
        return String.format("FrequentRoute{cum#%d → cum#%d, tanSuat=%d, waypoints=%d, matched=%s, conf=%.2f, radio=%.2f}",
                fromClusterId, toClusterId, frequency, path.size(), mapMatched, confidence, radioContinuityScore);
    }
}

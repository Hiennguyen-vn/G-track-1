package com.example.gps.model;

import com.example.gps.service.FrequentPlacesPipeline;

/**
 * Cau hinh tham so pipeline toi uu theo loai phuong tien di chuyen.
 *
 * <p>Moi profile chua mot bo {@link FrequentPlacesPipeline.Params} phu hop
 * voi dac tinh GPS va hanh vi di chuyen cua phuong tien do:</p>
 *
 * <ul>
 *   <li>{@link #AUTO} — Tu suy luan nguong loc theo phan bo toc do trong track</li>
 *   <li>{@link #MAC_DINH} — Nguoi di bo / xe may noi do toc do thap</li>
 *   <li>{@link #XE_MAY} — Xe may / xe cho ca nhan (duoi 45 m/s)</li>
 *   <li>{@link #O_TO} — O to ca nhan / xe tai nhe (duoi 60 m/s)</li>
 *   <li>{@link #TAU_HOA} — Tau hoa / tau dien noi do (duoi 100 m/s)</li>
 * </ul>
 *
 * <p>Su dung qua API: {@code GET /api/demo?vehicleProfile=O_TO}</p>
 * <p>Su dung qua code: {@code FrequentPlacesPipeline.forVehicle(VehicleProfile.O_TO)}</p>
 */
public enum VehicleProfile {

    /**
     * Tu dong suy luan profile theo du lieu dau vao.
     *
     * <p>Gia tri nay chi la che do dieu phoi o tang API. Khi goi
     * {@link #toParams()} truc tiep, no tra ve tham so mac dinh an toan;
     * API se dung AutoVehicleProfileDetector de tinh tham so theo track.</p>
     */
    AUTO(
            5.0,
            60.0,
            0.05,
            10.0,
            100.0,
            180L,
            120.0,
            1
    ),

    /**
     * Nguoi di bo / xe may toc do thap — tham so mac dinh, phu hop khi khong biet
     * truoc loai phuong tien.
     *
     * <ul>
     *   <li>maxSpeedMps = 30 m/s (~108 km/h): loai GPS glitch ro rang</li>
     *   <li>spDistMeters = 80m, spTimeSec = 180s: detect ca diem dung ngan</li>
     *   <li>dbscanEpsMeters = 100m: gom cac diem trong cung mot khu vuc</li>
     *   <li>dbscanMinPts = 1: giu ca diem dung don le de nguoi dung ra soat</li>
     * </ul>
     */
    MAC_DINH(
            5.0,   // maxHdop
            30.0,  // maxSpeedMps   (~108 km/h)
            0.01,  // kfProcessNoise — it bien dong, muot hon
            8.0,   // kfMeasurementStd (m)
            80.0,  // spDistMeters
            180L,  // spTimeSeconds = 3 phut
            100.0, // dbscanEpsMeters
            1      // dbscanMinPts
    ),

    /**
     * Xe may / xe cao toc 2 banh.
     *
     * <ul>
     *   <li>maxSpeedMps = 45 m/s (~162 km/h): bao gom ca xe may the thao</li>
     *   <li>kfProcessNoise tang nhe: vi tri thay doi nhanh hon o toc do cao</li>
     *   <li>spDistMeters = 60m, spTimeSec = 180s: diem dung nho gon hon (via he)</li>
     *   <li>dbscanEpsMeters = 100m: gom cac diem trong cung mot khu vuc</li>
     * </ul>
     */
    XE_MAY(
            5.0,   // maxHdop
            45.0,  // maxSpeedMps   (~162 km/h)
            0.02,  // kfProcessNoise — tang nhe theo toc do
            8.0,   // kfMeasurementStd (m)
            60.0,  // spDistMeters — diem dung nho hon
            180L,  // spTimeSeconds = 3 phut
            100.0, // dbscanEpsMeters
            1      // dbscanMinPts
    ),

    /**
     * O to ca nhan / xe tai nhe.
     *
     * <ul>
     *   <li>maxSpeedMps = 60 m/s (~216 km/h): bao gom ca cao toc</li>
     *   <li>kfProcessNoise = 0.05: bien dong vi tri lon hon khi cao toc</li>
     *   <li>kfMeasurementStd = 10m: GPS o to thuong bi anh huong boi kim loai xe</li>
     *   <li>spDistMeters = 100m: bao gom ca bai do xe, noi dau xe duong</li>
     *   <li>dbscanEpsMeters = 120m: cum dia diem rong hon (bai do xe lon)</li>
     * </ul>
     */
    O_TO(
            5.0,   // maxHdop
            60.0,  // maxSpeedMps   (~216 km/h)
            0.05,  // kfProcessNoise — bien dong nhieu hon o cao toc
            10.0,  // kfMeasurementStd (m) — GPS trong xe thuong nhieu hon
            100.0, // spDistMeters — bao gom bai do xe
            180L,  // spTimeSeconds = 3 phut
            120.0, // dbscanEpsMeters — khu vuc bai do xe rong
            1      // dbscanMinPts
    ),

    /**
     * Tau hoa / tau dien noi do / tau metro.
     *
     * <ul>
     *   <li>maxHdop = 8.0: tau di qua ham, cau, toa nha → HDOP co the xau hon</li>
     *   <li>maxSpeedMps = 100 m/s (~360 km/h): bao gom ca tau cao toc</li>
     *   <li>kfProcessNoise = 0.10: vi tri thay doi rat nhanh khi tau chay</li>
     *   <li>kfMeasurementStd = 15m: mat tin hieu GPS trong ham tao nhieu lon</li>
     *   <li>spDistMeters = 300m: ga tau co the dai 200-400m</li>
     *   <li>spTimeSeconds = 180s: tau chi dung ngan tai moi ga</li>
     *   <li>dbscanEpsMeters = 500m: toan bo khu vuc ga tau</li>
     * </ul>
     */
    TAU_HOA(
            8.0,   // maxHdop — cho phep GPS kem hon (trong ham/cau)
            100.0, // maxSpeedMps   (~360 km/h)
            0.10,  // kfProcessNoise — bien dong rat lon khi tau chay nhanh
            15.0,  // kfMeasurementStd (m) — nhieu GPS trong ham
            300.0, // spDistMeters — chieu dai ga tau
            180L,  // spTimeSeconds = 3 phut dung tai ga
            500.0, // dbscanEpsMeters — toan bo khu vuc ga tau
            1      // dbscanMinPts
    );

    // ---- Tham so pipeline ----
    private final double maxHdop;
    private final double maxSpeedMps;
    private final double kfProcessNoise;
    private final double kfMeasurementStd;
    private final double spDistMeters;
    private final long spTimeSeconds;
    private final double dbscanEpsMeters;
    private final int dbscanMinPts;

    VehicleProfile(double maxHdop, double maxSpeedMps,
                   double kfProcessNoise, double kfMeasurementStd,
                   double spDistMeters, long spTimeSeconds,
                   double dbscanEpsMeters, int dbscanMinPts) {
        this.maxHdop = maxHdop;
        this.maxSpeedMps = maxSpeedMps;
        this.kfProcessNoise = kfProcessNoise;
        this.kfMeasurementStd = kfMeasurementStd;
        this.spDistMeters = spDistMeters;
        this.spTimeSeconds = spTimeSeconds;
        this.dbscanEpsMeters = dbscanEpsMeters;
        this.dbscanMinPts = dbscanMinPts;
    }

    /**
     * Chuyen doi profile nay thanh bo tham so {@link FrequentPlacesPipeline.Params}.
     *
     * @return Params phu hop voi loai phuong tien nay
     */
    public FrequentPlacesPipeline.Params toParams() {
        return new FrequentPlacesPipeline.Params(
                maxHdop,
                maxSpeedMps,
                kfProcessNoise,
                kfMeasurementStd,
                spDistMeters,
                spTimeSeconds,
                dbscanEpsMeters,
                dbscanMinPts,
                true
        );
    }

    // ---- Getters (de tham khao hoac ghi log) ----

    public double getMaxHdop() { return maxHdop; }
    public double getMaxSpeedMps() { return maxSpeedMps; }
    public double getKfProcessNoise() { return kfProcessNoise; }
    public double getKfMeasurementStd() { return kfMeasurementStd; }
    public double getSpDistMeters() { return spDistMeters; }
    public long getSpTimeSeconds() { return spTimeSeconds; }
    public double getDbscanEpsMeters() { return dbscanEpsMeters; }
    public int getDbscanMinPts() { return dbscanMinPts; }
}

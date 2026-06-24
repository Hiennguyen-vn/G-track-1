package com.example.gps.model;

/**
 * Mot diem truy cap WiFi trong ban quet (scan).
 * Parse tu JSON trong truong "DuLieuWifi" cua GpsPoint.
 *
 * <p>Vi du JSON goc: {@code {"mac":"B8:29:03:38:27:E8","rssi":-84,"chn":8}}</p>
 *
 * @param mac  dia chi MAC cua access point (vi du: "B8:29:03:38:27:E8")
 * @param rssi cuong do tin hieu (dBm, gia tri am, cang gan 0 cang manh)
 * @param chn  kenh WiFi (channel)
 */
public record WifiScanEntry(String mac, int rssi, int chn) {

    /**
     * MAC address chuan hoa (upper-case) de so sanh nhat quan.
     */
    public String normalizedMac() {
        return mac != null ? mac.toUpperCase() : "";
    }
}

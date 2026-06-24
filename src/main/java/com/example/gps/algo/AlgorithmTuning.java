package com.example.gps.algo;

/**
 * Tham so tinh chinh thuat toan — doc tu {@code pipeline.algorithm.*} hoac dung mac dinh.
 */
public record AlgorithmTuning(
        double maxAccelerationMps2,
        double maxHeadingChangeDegPerSec,
        boolean driftFilterEnabled,
        int driftFilterWindow,
        double driftMaxDisplacementMeters,
        double wifiMergeThreshold,
        int minWifiOverlap,
        int minWifiApCountForMerge,
        int maxRouteWaypoints) {

    public static AlgorithmTuning defaults() {
        return new AlgorithmTuning(
                12.0,   // ~1.2g — vuot nguong xe thong thuong
                120.0,  // do/giay — re gap bat thuong
                true,
                5,
                25.0,   // met — drift cham khi dung yen
                0.85,
                2,      // toi thieu 2 AP chung
                3,      // can >= 3 AP moi merge bang WiFi
                200);
    }
}

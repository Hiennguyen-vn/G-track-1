package com.example.gps.algo;

import com.example.gps.model.GpsPoint;
import com.example.gps.model.WifiFingerprint;
import com.example.gps.model.WifiScanEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StayPointConfidenceCalculatorTest {

    @Test
    void compute_rewardsStableWifiCellAndTacSignals() {
        String wifi = "[{\"mac\":\"AA:BB:CC:DD:EE:01\",\"rssi\":-55,\"chn\":1},"
                + "{\"mac\":\"AA:BB:CC:DD:EE:02\",\"rssi\":-63,\"chn\":6}]";
        List<GpsPoint> stable = List.of(
                point(21.0, 105.0, 0L, 2.0, wifi, "CELL-A", "TAC-1"),
                point(21.00001, 105.00001, 300L, 2.0, wifi, "CELL-A", "TAC-1"),
                point(21.00002, 105.00001, 600L, 2.5, wifi, "CELL-A", "TAC-1"),
                point(21.00001, 105.0, 900L, 2.0, wifi, "CELL-A", "TAC-1")
        );
        List<GpsPoint> noisy = List.of(
                point(21.0, 105.0, 0L, 2.0, wifi, "CELL-A", "TAC-1"),
                point(21.00001, 105.00001, 300L, 2.0,
                        "[{\"mac\":\"FF:EE:DD:CC:BB:01\",\"rssi\":-90,\"chn\":11}]",
                        "CELL-B", "TAC-9"),
                point(21.00002, 105.00001, 600L, 2.5,
                        "[{\"mac\":\"11:22:33:44:55:66\",\"rssi\":-88,\"chn\":3}]",
                        "CELL-C", "TAC-8"),
                point(21.00001, 105.0, 900L, 2.0,
                        "[{\"mac\":\"77:88:99:AA:BB:CC\",\"rssi\":-87,\"chn\":9}]",
                        "CELL-D", "TAC-7")
        );

        WifiFingerprint stableWifi = new WifiFingerprint.Builder()
                .addScan(List.of(
                        new WifiScanEntry("AA:BB:CC:DD:EE:01", -55, 1),
                        new WifiScanEntry("AA:BB:CC:DD:EE:02", -63, 6)))
                .build();
        WifiFingerprint noisyWifi = new WifiFingerprint.Builder()
                .addScan(List.of(new WifiScanEntry("FF:EE:DD:CC:BB:01", -90, 11)))
                .build();

        var stableResult = StayPointConfidenceCalculator.compute(
                stable, 900L, 900L, stableWifi, "CELL-A", "TAC-1");
        var noisyResult = StayPointConfidenceCalculator.compute(
                noisy, 900L, 900L, noisyWifi, "CELL-A", "TAC-1");

        assertTrue(stableResult.confidence() > noisyResult.confidence(),
                "Tin hieu WiFi/cell/TAC on dinh phai tang confidence stay point");
    }
}

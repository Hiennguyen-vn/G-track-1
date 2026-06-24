package com.example.gps.streaming;

import com.example.gps.model.StayPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnlineStayPointDetectorTest {

    @Test
    void emitsStayPointWhenDeviceLeavesCluster() {
        OnlineStayPointDetector detector = new OnlineStayPointDetector(80.0, 900L, true);
        List<StayPoint> emitted = new ArrayList<>();

        // ~20 phut dung tai A (120 diem x 10s)
        for (int i = 0; i < 120; i++) {
            emitted.addAll(detector.onPoint(point(21.0, 105.0, i * 10L)));
        }
        assertTrue(emitted.isEmpty(), "Chua roi cum -> chua emit");

        // Di chuyen xa
        emitted.addAll(detector.onPoint(point(21.05, 105.05, 1300L)));

        assertEquals(1, emitted.size());
        assertTrue(emitted.get(0).getDwellMinutes() >= 15);
    }

    @Test
    void flush_emitsOpenClusterIfLongEnough() {
        OnlineStayPointDetector detector = new OnlineStayPointDetector(80.0, 900L, true);
        for (int i = 0; i < 120; i++) {
            detector.onPoint(point(21.0, 105.0, i * 10L));
        }
        List<StayPoint> flushed = detector.flush();
        assertEquals(1, flushed.size());
    }

    @Test
    void keepsClusterOpenWhenGpsJumpsButWifiAndTacStayStable() {
        OnlineStayPointDetector detector = new OnlineStayPointDetector(80.0, 900L, true);
        String wifi = "[{\"mac\":\"AA:BB:CC:DD:EE:01\",\"rssi\":-58,\"chn\":1},"
                + "{\"mac\":\"AA:BB:CC:DD:EE:02\",\"rssi\":-66,\"chn\":6}]";

        for (int i = 0; i < 120; i++) {
            detector.onPoint(point(21.0, 105.0, i * 10L, 2.0, wifi, "CELL-A", "TAC-1"));
        }

        List<StayPoint> emitted = detector.onPoint(
                point(21.00095, 105.00095, 1210L, 2.0, wifi, "CELL-B", "TAC-1"));

        assertTrue(emitted.isEmpty(), "GPS jump nhe nhung radio context giong nhau -> chua dong stay");

        List<StayPoint> flushed = detector.flush();
        assertEquals(1, flushed.size());
        assertEquals("TAC-1", flushed.get(0).getDominantTac());
        assertTrue(flushed.get(0).getConfidence() > 0.5);
    }

    @Test
    void emitsStayWhenGpsAndRadioContextBothChange() {
        OnlineStayPointDetector detector = new OnlineStayPointDetector(80.0, 900L, true);
        String wifiA = "[{\"mac\":\"AA:BB:CC:DD:EE:01\",\"rssi\":-58,\"chn\":1}]";
        String wifiB = "[{\"mac\":\"FF:EE:DD:CC:BB:01\",\"rssi\":-84,\"chn\":11}]";

        for (int i = 0; i < 120; i++) {
            detector.onPoint(point(21.0, 105.0, i * 10L, 2.0, wifiA, "CELL-A", "TAC-1"));
        }

        List<StayPoint> emitted = detector.onPoint(
                point(21.0012, 105.0012, 1210L, 2.0, wifiB, "CELL-Z", "TAC-9"));

        assertEquals(1, emitted.size(), "Khi GPS va radio context cung doi phai dong stay");
        StayPoint stay = emitted.get(0);
        assertNotNull(stay.getWifiFingerprint());
        assertEquals("CELL-A", stay.getDominantMaCell());
        assertEquals("TAC-1", stay.getDominantTac());
    }
}

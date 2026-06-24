package com.example.gps.algo;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.StayPoint;
import com.example.gps.model.WifiFingerprint;
import com.example.gps.model.WifiScanEntry;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.T0;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StayPointClustererTest {

    private StayPoint stay(double lat, double lon, int dwellMinutes) {
        OffsetDateTime arrival = T0;
        OffsetDateTime departure = T0.plusMinutes(dwellMinutes);
        return new StayPoint(lat, lon, arrival, departure, 10);
    }

    private WifiFingerprint wifi(String... macs) {
        WifiFingerprint.Builder builder = new WifiFingerprint.Builder();
        for (int i = 0; i < macs.length; i++) {
            builder.addScan(List.of(new WifiScanEntry(macs[i], -55 - i * 5, 1 + i)));
        }
        return builder.build();
    }

    private StayPoint stay(double lat, double lon, int dwellMinutes,
                           WifiFingerprint wifi, String cell, String tac) {
        OffsetDateTime arrival = T0;
        OffsetDateTime departure = T0.plusMinutes(dwellMinutes);
        return new StayPoint(lat, lon, arrival, departure, 10, wifi, cell, tac, 0.8, 12.0);
    }

    @Test
    void clustersNearbyStaysAndDropsNoise() {
        List<StayPoint> stays = new ArrayList<>();
        // 3 diem dung gan A (trong ban kinh ~100m)
        stays.add(stay(21.00000, 105.00000, 30));
        stays.add(stay(21.00030, 105.00000, 40)); // ~33m
        stays.add(stay(21.00000, 105.00040, 20)); // ~41m
        // 1 diem dung le loi cach ~2.8km -> nhieu
        stays.add(stay(21.02000, 105.02000, 25));

        StayPointClusterer clusterer = new StayPointClusterer(100.0, 2);
        List<FrequentLocation> locations = clusterer.cluster(stays);

        assertEquals(1, locations.size(), "Chi nen co 1 cum (diem le loi bi loai)");
        assertEquals(3, locations.get(0).getVisitCount(), "Cum phai gom 3 diem dung");
    }

    @Test
    void separatesTwoDistinctClusters() {
        List<StayPoint> stays = new ArrayList<>();
        stays.add(stay(21.00000, 105.00000, 30));
        stays.add(stay(21.00020, 105.00000, 30));
        stays.add(stay(21.05000, 105.05000, 30));
        stays.add(stay(21.05020, 105.05000, 30));

        StayPointClusterer clusterer = new StayPointClusterer(100.0, 2);
        List<FrequentLocation> locations = clusterer.cluster(stays);

        assertEquals(2, locations.size(), "Phai tach thanh 2 cum rieng biet");
    }

    @Test
    void mergesNearbyClustersWhenWifiAndTacShowSamePlace() {
        WifiFingerprint wifiA = wifi("M1", "M2", "M3");
        WifiFingerprint wifiB = wifi("M1", "M2", "M3");
        List<StayPoint> stays = new ArrayList<>();
        stays.add(stay(21.00000, 105.00000, 30, wifiA, "CELL-A", "TAC-1"));
        stays.add(stay(21.00020, 105.00000, 30, wifiA, "CELL-A", "TAC-1"));
        stays.add(stay(21.00110, 105.00110, 30, wifiB, "CELL-B", "TAC-1"));
        stays.add(stay(21.00125, 105.00105, 30, wifiB, "CELL-B", "TAC-1"));

        StayPointClusterer clusterer = new StayPointClusterer(80.0, 2);
        List<FrequentLocation> locations = clusterer.cluster(stays);

        assertEquals(1, locations.size(), "Hai cum drift nhe nhung cung WiFi/TAC nen phai duoc merge");
        assertEquals(4, locations.get(0).getVisitCount());
        assertEquals("TAC-1", locations.get(0).getDominantTac());
    }

    @Test
    void doesNotMergeWhenGpsAndRadioContextDisagree() {
        List<StayPoint> stays = new ArrayList<>();
        stays.add(stay(21.00000, 105.00000, 30, wifi("A1", "A2", "A3"), "CELL-A", "TAC-1"));
        stays.add(stay(21.00020, 105.00000, 30, wifi("A1", "A2", "A3"), "CELL-A", "TAC-1"));
        stays.add(stay(21.00110, 105.00110, 30, wifi("B1", "B2", "B3"), "CELL-Z", "TAC-9"));
        stays.add(stay(21.00125, 105.00105, 30, wifi("B1", "B2", "B3"), "CELL-Z", "TAC-9"));

        StayPointClusterer clusterer = new StayPointClusterer(80.0, 2);
        List<FrequentLocation> locations = clusterer.cluster(stays);

        assertEquals(2, locations.size(), "Khong duoc merge khi ca WiFi, cell va TAC deu khac");
    }

    @Test
    void dropsShortSingletonNearStrongClusterWithSameTac() {
        List<StayPoint> stays = new ArrayList<>();
        stays.add(stay(21.00000, 105.00000, 60, null, "CELL-A", "TAC-1"));
        stays.add(stay(21.00020, 105.00000, 45, null, "CELL-A", "TAC-1"));
        stays.add(stay(21.00000, 105.00020, 50, null, "CELL-A", "TAC-1"));
        // ~250m away, only 7 minutes, same TAC: likely GPS drift around the strong place.
        stays.add(stay(21.00225, 105.00000, 7, null, "CELL-B", "TAC-1"));

        StayPointClusterer clusterer = new StayPointClusterer(100.0, 1);
        List<FrequentLocation> locations = clusterer.cluster(stays);

        assertEquals(1, locations.size(), "Singleton ngan gan cum manh cung TAC nen bi loai nhu drift");
        assertEquals(3, locations.get(0).getVisitCount());
    }
}

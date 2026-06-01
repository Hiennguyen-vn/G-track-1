package com.example.gps.algo;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.StayPoint;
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
}

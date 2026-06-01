package com.example.gps.algo;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.StayPoint;
import com.example.gps.util.GeoUtils;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Gom cum cac diem dung bang DBSCAN (dung khoang cach Haversine theo met) de
 * tim cac "dia diem thuong den". Moi cum gom cac lan ghe o cung mot khu vuc.
 *
 * <p>DBSCAN phu hop vi: khong can biet truoc so cum, tu loai bo nhieu (cac diem
 * dung le te chi xuat hien 1 lan se bi coi la noise neu minPts > 1).</p>
 */
public class StayPointClusterer {

    private static final int UNCLASSIFIED = 0;
    private static final int NOISE = -1;

    private final double epsMeters;
    private final int minPts;

    /**
     * @param epsMeters ban kinh lan can (met) de coi hai diem dung la "gan nhau"
     * @param minPts    so diem dung toi thieu de tao thanh mot cum
     */
    public StayPointClusterer(double epsMeters, int minPts) {
        this.epsMeters = epsMeters;
        this.minPts = minPts;
    }

    public List<FrequentLocation> cluster(List<StayPoint> stayPoints) {
        int n = stayPoints.size();
        int[] labels = new int[n]; // 0 = chua xet, -1 = noise, >0 = id cum
        int clusterId = 0;

        for (int i = 0; i < n; i++) {
            if (labels[i] != UNCLASSIFIED) {
                continue;
            }
            List<Integer> neighbors = regionQuery(stayPoints, i);
            if (neighbors.size() < minPts) {
                labels[i] = NOISE;
            } else {
                clusterId++;
                expandCluster(stayPoints, labels, i, neighbors, clusterId);
            }
        }

        return buildLocations(stayPoints, labels, clusterId);
    }

    private void expandCluster(List<StayPoint> pts, int[] labels, int seedIdx,
                               List<Integer> neighbors, int clusterId) {
        labels[seedIdx] = clusterId;

        // Dung chi so chay vi danh sach neighbors co the mo rong trong vong lap.
        for (int k = 0; k < neighbors.size(); k++) {
            int idx = neighbors.get(k);
            if (labels[idx] == NOISE) {
                labels[idx] = clusterId; // diem bien
            }
            if (labels[idx] != UNCLASSIFIED) {
                continue;
            }
            labels[idx] = clusterId;
            List<Integer> idxNeighbors = regionQuery(pts, idx);
            if (idxNeighbors.size() >= minPts) {
                // gop them lang gieng moi (tranh trung lap khong bat buoc cho dung)
                for (Integer nb : idxNeighbors) {
                    if (!neighbors.contains(nb)) {
                        neighbors.add(nb);
                    }
                }
            }
        }
    }

    private List<Integer> regionQuery(List<StayPoint> pts, int center) {
        List<Integer> result = new ArrayList<>();
        StayPoint c = pts.get(center);
        for (int i = 0; i < pts.size(); i++) {
            StayPoint o = pts.get(i);
            double d = GeoUtils.haversine(c.getLat(), c.getLon(), o.getLat(), o.getLon());
            if (d <= epsMeters) {
                result.add(i);
            }
        }
        return result;
    }

    private List<FrequentLocation> buildLocations(List<StayPoint> pts, int[] labels,
                                                  int maxClusterId) {
        List<FrequentLocation> locations = new ArrayList<>();
        for (int cid = 1; cid <= maxClusterId; cid++) {
            List<StayPoint> members = new ArrayList<>();
            double sumLat = 0;
            double sumLon = 0;
            long totalDwell = 0;
            OffsetDateTime first = null;
            OffsetDateTime last = null;

            for (int i = 0; i < pts.size(); i++) {
                if (labels[i] != cid) {
                    continue;
                }
                StayPoint sp = pts.get(i);
                members.add(sp);
                sumLat += sp.getLat();
                sumLon += sp.getLon();
                totalDwell += sp.getDwellMinutes();
                if (first == null || sp.getArrival().isBefore(first)) {
                    first = sp.getArrival();
                }
                if (last == null || sp.getDeparture().isAfter(last)) {
                    last = sp.getDeparture();
                }
            }

            if (!members.isEmpty()) {
                locations.add(new FrequentLocation(
                        cid,
                        sumLat / members.size(),
                        sumLon / members.size(),
                        members.size(),
                        totalDwell,
                        first,
                        last,
                        members));
            }
        }

        // Sap xep theo so lan ghe giam dan cho de doc.
        locations.sort(Comparator.comparingInt(FrequentLocation::getVisitCount).reversed());
        return locations;
    }
}

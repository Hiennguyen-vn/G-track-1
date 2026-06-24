package com.example.gps.algo;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.StayPoint;
import com.example.gps.model.WifiFingerprint;
import com.example.gps.util.GeoUtils;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Gom cum cac diem dung bang DBSCAN (dung khoang cach Haversine theo met) de
 * tim cac "dia diem thuong den". Moi cum gom cac lan ghe o cung mot khu vuc.
 *
 * <p>DBSCAN phu hop vi: khong can biet truoc so cum, tu loai bo nhieu (cac diem
 * dung le te chi xuat hien 1 lan se bi coi la noise neu minPts > 1).</p>
 */
public class StayPointClusterer {
    private static final double LOCATION_MERGE_SCORE_THRESHOLD = 0.72;
    private static final double GPS_HARD_LIMIT_MULTIPLIER = 4.0;
    private static final double DRIFT_SINGLETON_NEAR_STRONG_CLUSTER_M = 300.0;
    private static final long DRIFT_SINGLETON_MAX_DWELL_MINUTES = 10L;
    private static final int STRONG_CLUSTER_MIN_VISITS = 3;

    private static final int UNCLASSIFIED = 0;
    private static final int NOISE = -1;

    private final double epsMeters;
    private final int minPts;
    private final double wifiMergeThreshold;
    private final int minWifiOverlap;
    private final int minWifiApCountForMerge;

    /**
     * @param epsMeters ban kinh lan can (met) de coi hai diem dung la "gan nhau"
     * @param minPts    so diem dung toi thieu de tao thanh mot cum
     */
    public StayPointClusterer(double epsMeters, int minPts) {
        this(epsMeters, minPts, AlgorithmTuning.defaults());
    }

    public StayPointClusterer(double epsMeters, int minPts, AlgorithmTuning tuning) {
        this.epsMeters = epsMeters;
        this.minPts = minPts;
        this.wifiMergeThreshold = tuning.wifiMergeThreshold();
        this.minWifiOverlap = tuning.minWifiOverlap();
        this.minWifiApCountForMerge = tuning.minWifiApCountForMerge();
    }

    public List<FrequentLocation> cluster(List<StayPoint> stayPoints) {
        int n = stayPoints.size();
        int[] labels = new int[n]; // 0 = chua xet, -1 = noise, >0 = id cum
        int clusterId = 0;

        // Xay dung grid index mot lan: O(n)
        // Tranh O(n^2) cua brute-force regionQuery khi n lon.
        GridIndex index = new GridIndex(stayPoints, epsMeters);

        for (int i = 0; i < n; i++) {
            if (labels[i] != UNCLASSIFIED) {
                continue;
            }
            List<Integer> neighbors = regionQuery(stayPoints, index, i);
            if (neighbors.size() < minPts) {
                labels[i] = NOISE;
            } else {
                clusterId++;
                // Chuyen sang LinkedHashSet de deduplication O(1) trong expandCluster
                LinkedHashSet<Integer> neighborSet = new LinkedHashSet<>(neighbors);
                expandCluster(stayPoints, index, labels, i, neighborSet, clusterId);
            }
        }

        return removeLikelyDriftSingletons(
                mergeByWifiFingerprint(buildLocations(stayPoints, labels, clusterId)));
    }

    private void expandCluster(List<StayPoint> pts, GridIndex index, int[] labels, int seedIdx,
                               LinkedHashSet<Integer> neighbors, int clusterId) {
        labels[seedIdx] = clusterId;

        // Dung ArrayList de truy cap theo chi so (Set khong ho tro get(k))
        // LinkedHashSet dam bao thu tu chen vao, tranh trung lap voi O(1) moi add()
        List<Integer> neighborList = new ArrayList<>(neighbors);
        for (int k = 0; k < neighborList.size(); k++) {
            int idx = neighborList.get(k);
            if (labels[idx] == NOISE) {
                labels[idx] = clusterId; // diem bien
            }
            if (labels[idx] != UNCLASSIFIED) {
                continue;
            }
            labels[idx] = clusterId;
            List<Integer> idxNeighbors = regionQuery(pts, index, idx);
            if (idxNeighbors.size() >= minPts) {
                // Them lang gieng moi: Set.add() tu bo qua trung lap, O(1)
                for (Integer nb : idxNeighbors) {
                    if (neighbors.add(nb)) {  // tra ve true neu them moi thanh cong
                        neighborList.add(nb); // dong bo voi working list
                    }
                }
            }
        }
    }

    /**
     * Tim tat ca diem dung trong ban kinh epsMeters so voi diem center.
     *
     * <p>Su dung GridIndex de giai han ung vien xuong ~9 o luoi thay vi quet toan bo n diem.
     * Ket qua van chinh xac tuyet doi vi khoang cach Haversine duoc kiem tra.
     * Do phuc tap trung binh: O(k) voi k la so diem trong 9 o luoi.</p>
     */
    private List<Integer> regionQuery(List<StayPoint> pts, GridIndex index, int center) {
        List<Integer> result = new ArrayList<>();
        StayPoint c = pts.get(center);
        // Lay cac ung vien tu 9 o luoi xung quanh
        List<Integer> candidates = index.getCandidates(c.getLat(), c.getLon());
        for (int i : candidates) {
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
                FrequentLocation loc = new FrequentLocation(
                        cid,
                        sumLat / members.size(),
                        sumLon / members.size(),
                        members.size(),
                        totalDwell,
                        first,
                        last,
                        members);

                // Gan WiFi fingerprint va MaCell cho FrequentLocation
                enrichWithWifiAndCell(loc, members);

                locations.add(loc);
            }
        }

        // Sap xep theo so lan ghe giam dan cho de doc.
        locations.sort(Comparator.comparingInt(FrequentLocation::getVisitCount).reversed());
        return locations;
    }

    /**
     * Tong hop WiFi fingerprint va dominant MaCell tu cac StayPoint thanh vien
     * va gan cho FrequentLocation.
     */
    private void enrichWithWifiAndCell(FrequentLocation loc, List<StayPoint> members) {
        // Merge WiFi fingerprint tu tat ca StayPoint thanh vien
        WifiFingerprint merged = null;
        Map<String, Integer> cellCounts = new HashMap<>();
        Map<String, Integer> tacCounts = new HashMap<>();
        double confidenceSum = 0.0;
        double signalQualitySum = 0.0;
        int scoreCount = 0;

        for (StayPoint sp : members) {
            if (sp.getWifiFingerprint() != null && !sp.getWifiFingerprint().isEmpty()) {
                merged = WifiFingerprint.merge(merged, sp.getWifiFingerprint());
            }
            if (sp.getDominantMaCell() != null) {
                cellCounts.put(sp.getDominantMaCell(),
                        cellCounts.getOrDefault(sp.getDominantMaCell(), 0) + 1);
            }
            if (sp.getDominantTac() != null) {
                tacCounts.put(sp.getDominantTac(),
                        tacCounts.getOrDefault(sp.getDominantTac(), 0) + 1);
            }
            confidenceSum += sp.getConfidence();
            signalQualitySum += sp.getSignalQualityScore();
            scoreCount++;
        }

        if (merged != null && !merged.isEmpty()) {
            loc.setWifiFingerprint(merged);
        }

        // MaCell xuat hien nhieu nhat trong cum
        cellCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .ifPresent(e -> loc.setDominantMaCell(e.getKey()));
        tacCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .ifPresent(e -> loc.setDominantTac(e.getKey()));
        if (scoreCount > 0) {
            loc.setAverageStayConfidence(confidenceSum / scoreCount);
            loc.setSignalQualityScore(signalQualitySum / scoreCount);
        }
    }

    /**
     * Buoc hau xu ly: merge cac FrequentLocation co WiFi fingerprint tuong dong.
     *
     * <p>Hai location duoc merge khi diem tong hop GPS + WiFi + cell + TAC du lon,
     * hoac khi WiFi/Cell cho thay day la cung mot cho du GPS bi drift.</p>
     */
    private List<FrequentLocation> mergeByWifiFingerprint(List<FrequentLocation> locations) {
        if (locations.size() <= 1) {
            return locations;
        }

        // Danh dau cac location da bi merge (index -> true)
        boolean[] merged = new boolean[locations.size()];
        List<FrequentLocation> result = new ArrayList<>();

        for (int i = 0; i < locations.size(); i++) {
            if (merged[i]) continue;

            FrequentLocation locA = locations.get(i);
            List<StayPoint> combinedMembers = new ArrayList<>(locA.getMembers());
            int combinedVisits = locA.getVisitCount();
            long combinedDwell = locA.getTotalDwellMinutes();
            WifiFingerprint combinedWifi = locA.getWifiFingerprint();
            OffsetDateTime first = locA.getFirstSeen();
            OffsetDateTime last = locA.getLastSeen();

            for (int j = i + 1; j < locations.size(); j++) {
                if (merged[j]) continue;

                FrequentLocation locB = locations.get(j);
                if (shouldMerge(locA, locB)) {
                    merged[j] = true;
                    combinedMembers.addAll(locB.getMembers());
                    combinedVisits += locB.getVisitCount();
                    combinedDwell += locB.getTotalDwellMinutes();
                    combinedWifi = WifiFingerprint.merge(combinedWifi, locB.getWifiFingerprint());
                    if (locB.getFirstSeen() != null && (first == null || locB.getFirstSeen().isBefore(first))) {
                        first = locB.getFirstSeen();
                    }
                    if (locB.getLastSeen() != null && (last == null || locB.getLastSeen().isAfter(last))) {
                        last = locB.getLastSeen();
                    }
                }
            }

            // Tinh lai toa do trung binh tu tat ca members
            double sumLat = 0, sumLon = 0;
            for (StayPoint sp : combinedMembers) {
                sumLat += sp.getLat();
                sumLon += sp.getLon();
            }

            FrequentLocation mergedLoc = new FrequentLocation(
                    locA.getClusterId(),
                    sumLat / combinedMembers.size(),
                    sumLon / combinedMembers.size(),
                    combinedVisits,
                    combinedDwell,
                    first, last,
                    combinedMembers);
            mergedLoc.setLabel(locA.getLabel());
            mergedLoc.setWifiFingerprint(combinedWifi);

            // Chon MaCell dominant tu combined members
            Map<String, Integer> cellCounts = new HashMap<>();
            Map<String, Integer> tacCounts = new HashMap<>();
            for (StayPoint sp : combinedMembers) {
                if (sp.getDominantMaCell() != null) {
                    cellCounts.put(sp.getDominantMaCell(),
                            cellCounts.getOrDefault(sp.getDominantMaCell(), 0) + 1);
                }
                if (sp.getDominantTac() != null) {
                    tacCounts.put(sp.getDominantTac(),
                            tacCounts.getOrDefault(sp.getDominantTac(), 0) + 1);
                }
            }
            cellCounts.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .ifPresent(e -> mergedLoc.setDominantMaCell(e.getKey()));
            tacCounts.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .ifPresent(e -> mergedLoc.setDominantTac(e.getKey()));

            result.add(mergedLoc);
        }

        result.sort(Comparator.comparingInt(FrequentLocation::getVisitCount).reversed());
        return result;
    }

    /**
     * Khi cho phep minPts=1 de tang do nhay, mot so diem dung ngan co the la GPS drift
     * quanh mot dia diem manh. Loai cac singleton ngan, gan cum lon va cung ngu canh radio.
     */
    private List<FrequentLocation> removeLikelyDriftSingletons(List<FrequentLocation> locations) {
        if (locations.size() <= 1) {
            return locations;
        }

        List<FrequentLocation> kept = new ArrayList<>();
        for (FrequentLocation loc : locations) {
            if (isLikelyDriftSingleton(loc, locations)) {
                continue;
            }
            kept.add(loc);
        }
        kept.sort(Comparator.comparingInt(FrequentLocation::getVisitCount).reversed());
        return kept;
    }

    private boolean isLikelyDriftSingleton(FrequentLocation candidate,
                                           List<FrequentLocation> locations) {
        if (candidate.getVisitCount() > 1
                || candidate.getTotalDwellMinutes() > DRIFT_SINGLETON_MAX_DWELL_MINUTES) {
            return false;
        }

        for (FrequentLocation other : locations) {
            if (other == candidate || other.getVisitCount() < STRONG_CLUSTER_MIN_VISITS) {
                continue;
            }
            double dist = GeoUtils.haversine(candidate.getLat(), candidate.getLon(),
                    other.getLat(), other.getLon());
            if (dist > DRIFT_SINGLETON_NEAR_STRONG_CLUSTER_M) {
                continue;
            }
            if (hasSameRadioContext(candidate, other)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasSameRadioContext(FrequentLocation a, FrequentLocation b) {
        String cellA = a.getDominantMaCell();
        String cellB = b.getDominantMaCell();
        if (cellA != null && cellB != null && cellA.equals(cellB)) {
            return true;
        }
        String tacA = a.getDominantTac();
        String tacB = b.getDominantTac();
        return tacA != null && tacB != null && tacA.equals(tacB);
    }

    /**
     * Kiem tra 2 FrequentLocation co nen merge khong.
     *
     * <p>Merge khi diem tong hop vuot nguong, trong do:
     * GPS quyet dinh hinh hoc, WiFi quyet dinh "same place", MaCell quyet dinh tinh lien tuc,
     * TAC quyet dinh cung vung phu song.</p>
     */
    private boolean shouldMerge(FrequentLocation a, FrequentLocation b) {
        double dist = GeoUtils.haversine(a.getLat(), a.getLon(), b.getLat(), b.getLon());
        if (dist > epsMeters * GPS_HARD_LIMIT_MULTIPLIER) {
            return false;
        }

        String cellA = a.getDominantMaCell();
        String cellB = b.getDominantMaCell();
        boolean sameMaCell = cellA != null && cellB != null && cellA.equals(cellB);
        String tacA = a.getDominantTac();
        String tacB = b.getDominantTac();
        boolean sameTac = tacA != null && tacB != null && tacA.equals(tacB);

        WifiFingerprint wfA = a.getWifiFingerprint();
        WifiFingerprint wfB = b.getWifiFingerprint();
        double wifiScore = 0.0;
        boolean wifiEligible = false;

        if (wfA != null && !wfA.isEmpty() && wfB != null && !wfB.isEmpty()) {
            if (wfA.size() >= minWifiApCountForMerge && wfB.size() >= minWifiApCountForMerge) {
                int overlap = wifiOverlapCount(wfA, wfB);
                if (overlap >= minWifiOverlap) {
                    wifiEligible = true;
                    wifiScore = clamp01(wfA.similarity(wfB) / wifiMergeThreshold);
                }
            }
        }

        double gpsScore = clamp01(1.0 - dist / (epsMeters * 3.0));
        double cellScore = sameMaCell ? 1.0 : 0.0;
        double tacScore = sameTac ? 1.0 : 0.0;

        double mergeScore = 0.40 * gpsScore
                + 0.35 * wifiScore
                + 0.15 * cellScore
                + 0.10 * tacScore;

        if (wifiEligible && wifiScore >= 0.95 && (sameMaCell || sameTac || dist <= epsMeters * 2.0)) {
            return true;
        }

        if (sameMaCell && sameTac && dist <= epsMeters * 3.0) {
            return true;
        }

        return mergeScore >= LOCATION_MERGE_SCORE_THRESHOLD;
    }

    private static int wifiOverlapCount(WifiFingerprint a, WifiFingerprint b) {
        int count = 0;
        for (String mac : a.getMacSet()) {
            if (b.getMacSet().contains(mac)) {
                count++;
            }
        }
        return count;
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    // ── GridIndex ─────────────────────────────────────────────────────────────

    /**
     * Spatial grid index don gian de tang toc regionQuery cua DBSCAN.
     *
     * <p>Chia vung dia ly thanh luoi o vuong kich thuoc {@code cellSizeDeg} do.
     * Moi stay point duoc map vao o luoi tuong ung. regionQuery chi quet
     * 9 o xung quanh diem truy van (3x3) thay vi toan bo n diem.
     *
     * <p>Do phuc tap: build O(n), query O(k) voi k = diem trong 9 o luoi.
     * Voi du lieu thuc te (vai chuc stay points), luon nhanh hon brute-force.
     */
    private static final class GridIndex {

        /** Kich thuoc o luoi tinh bang do (xap xi epsMeters). */
        private final double cellSizeDeg;

        /** Map tu (cellRow, cellCol) -> danh sach chi so stay point trong o do. */
        private final Map<Long, List<Integer>> grid = new HashMap<>();

        GridIndex(List<StayPoint> pts, double epsMeters) {
            // Tinh kich thuoc o luoi: 1 do vi do ~ 111_000 m
            // Chia epsMeters / 111_000 de co kich thuoc xap xi eps theo don vi do.
            this.cellSizeDeg = epsMeters / 111_000.0;
            for (int i = 0; i < pts.size(); i++) {
                StayPoint sp = pts.get(i);
                long key = cellKey(sp.getLat(), sp.getLon());
                grid.computeIfAbsent(key, k -> new ArrayList<>()).add(i);
            }
        }

        /**
         * Tra ve danh sach chi so cac stay point nam trong 9 o luoi xung quanh (lat, lon).
         * Mot so ung vien co the nam ngoai ban kinh eps that su;
         * regionQuery van can kiem tra khoang cach Haversine de loai chinh xac.
         */
        List<Integer> getCandidates(double lat, double lon) {
            long row = cellRow(lat);
            long col = cellCol(lon);
            List<Integer> candidates = new ArrayList<>();
            for (long dr = -1; dr <= 1; dr++) {
                for (long dc = -1; dc <= 1; dc++) {
                    long key = encodeKey(row + dr, col + dc);
                    List<Integer> cell = grid.get(key);
                    if (cell != null) {
                        candidates.addAll(cell);
                    }
                }
            }
            return candidates;
        }

        private long cellRow(double lat) {
            return (long) Math.floor(lat / cellSizeDeg);
        }

        private long cellCol(double lon) {
            return (long) Math.floor(lon / cellSizeDeg);
        }

        private long cellKey(double lat, double lon) {
            return encodeKey(cellRow(lat), cellCol(lon));
        }

        /** Encode (row, col) vao mot long 64-bit. Row chiem 32 bit cao, col 32 bit thap. */
        private static long encodeKey(long row, long col) {
            return (row << 32) ^ (col & 0xFFFFFFFFL);
        }
    }
}

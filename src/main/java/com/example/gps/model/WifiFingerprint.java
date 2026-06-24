package com.example.gps.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "Dau van tay WiFi" cua mot dia diem: tap hop cac MAC WiFi quet duoc tai do
 * cung voi RSSI trung binh cua moi MAC.
 *
 * <p>Hai fingerprint co the so sanh qua {@link #similarity(WifiFingerprint)}
 * bang chi so Jaccard: |A ∩ B| / |A ∪ B|. Gia tri 0.0 = hoan toan khac,
 * 1.0 = giong hoan toan.</p>
 *
 * <p>Cach tao: dung {@link Builder} de tich luy nhieu ban scan,
 * sau do goi {@link Builder#build()}.</p>
 */
public class WifiFingerprint {

    /** Tap tat ca MAC da quet duoc (upper-case, de-duplicated). */
    private final Set<String> macSet;

    /** RSSI trung binh cho moi MAC (tinh tu tat ca cac lan quet). */
    private final Map<String, Double> avgRssi;

    private WifiFingerprint(Set<String> macSet, Map<String, Double> avgRssi) {
        this.macSet = Collections.unmodifiableSet(macSet);
        this.avgRssi = Collections.unmodifiableMap(avgRssi);
    }

    /**
     * Tinh Jaccard similarity giua fingerprint nay va fingerprint khac.
     *
     * <p>Jaccard = |A ∩ B| / |A ∪ B|. Tra ve 0.0 neu mot trong hai rong.</p>
     *
     * @param other fingerprint de so sanh
     * @return gia tri [0.0, 1.0]
     */
    /**
     * Jaccard similarity tren tap MAC (khong xet RSSI).
     */
    public double jaccardSimilarity(WifiFingerprint other) {
        if (other == null || this.macSet.isEmpty() || other.macSet.isEmpty()) {
            return 0.0;
        }
        Set<String> intersection = new HashSet<>(this.macSet);
        intersection.retainAll(other.macSet);

        Set<String> union = new HashSet<>(this.macSet);
        union.addAll(other.macSet);

        if (union.isEmpty()) {
            return 0.0;
        }
        return (double) intersection.size() / union.size();
    }

    /**
     * Cosine similarity tren vector RSSI — router gan co trong so lon hon.
     * Dung lam metric mac dinh cho merge fingerprint.
     */
    public double cosineSimilarity(WifiFingerprint other) {
        if (other == null || this.macSet.isEmpty() || other.macSet.isEmpty()) {
            return 0.0;
        }
        Set<String> keys = new HashSet<>(this.macSet);
        keys.retainAll(other.macSet);
        if (keys.isEmpty()) {
            return 0.0;
        }

        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (String mac : keys) {
            double a = this.avgRssi.get(mac);
            double b = other.avgRssi.get(mac);
            dot += a * b;
        }
        for (String mac : this.macSet) {
            double a = this.avgRssi.get(mac);
            normA += a * a;
        }
        for (String mac : other.macSet) {
            double b = other.avgRssi.get(mac);
            normB += b * b;
        }
        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /** Alias: cosine similarity (weighted RSSI). */
    public double similarity(WifiFingerprint other) {
        return cosineSimilarity(other);
    }

    /**
     * Tra ve top-N MAC co RSSI manh nhat (gan 0 nhat).
     * Huu ich de hien thi tren API / frontend.
     *
     * @param n so luong MAC can lay
     * @return danh sach MAC sap xep theo RSSI giam dan (manh nhat truoc)
     */
    public List<String> topMacs(int n) {
        List<Map.Entry<String, Double>> entries = new ArrayList<>(avgRssi.entrySet());
        // RSSI am: -50 manh hon -90, nen sap xep giam dan (comparingDouble tra ve ascending,
        // reversed cho descending cua RSSI, tuc la -50 truoc -90)
        entries.sort(Comparator.comparingDouble((Map.Entry<String, Double> e) -> e.getValue()).reversed());
        List<String> result = new ArrayList<>();
        for (int i = 0; i < Math.min(n, entries.size()); i++) {
            result.add(entries.get(i).getKey());
        }
        return result;
    }

    public Set<String> getMacSet() {
        return macSet;
    }

    public Map<String, Double> getAvgRssi() {
        return avgRssi;
    }

    public boolean isEmpty() {
        return macSet.isEmpty();
    }

    public int size() {
        return macSet.size();
    }

    /**
     * Merge hai fingerprint thanh mot (ket hop tap MAC va trung binh RSSI).
     * Dung khi merge 2 cluster co cung dia diem.
     */
    public static WifiFingerprint merge(WifiFingerprint a, WifiFingerprint b) {
        if (a == null || a.isEmpty()) return b;
        if (b == null || b.isEmpty()) return a;

        Map<String, double[]> combined = new HashMap<>(); // mac -> [sumRssi, count]
        for (Map.Entry<String, Double> e : a.avgRssi.entrySet()) {
            combined.put(e.getKey(), new double[]{e.getValue(), 1});
        }
        for (Map.Entry<String, Double> e : b.avgRssi.entrySet()) {
            combined.merge(e.getKey(), new double[]{e.getValue(), 1},
                    (old, nw) -> new double[]{old[0] + nw[0], old[1] + nw[1]});
        }

        Set<String> macSet = new HashSet<>();
        Map<String, Double> avgRssi = new HashMap<>();
        for (Map.Entry<String, double[]> e : combined.entrySet()) {
            macSet.add(e.getKey());
            avgRssi.put(e.getKey(), e.getValue()[0] / e.getValue()[1]);
        }
        return new WifiFingerprint(macSet, avgRssi);
    }

    @Override
    public String toString() {
        return "WifiFingerprint{macs=" + macSet.size() + ", top3=" + topMacs(3) + "}";
    }

    // ── Builder ───────────────────────────────────────────────────────────────

    /**
     * Builder de tich luy nhieu ban quet WiFi (tu nhieu GpsPoint)
     * va tao ra mot WifiFingerprint tong hop.
     */
    public static class Builder {

        /** mac -> [sumRssi, count] de tinh trung binh. */
        private final Map<String, double[]> accumulator = new HashMap<>();

        /**
         * Them mot danh sach WiFi scan entries (tu 1 lan quet).
         */
        public Builder addScan(List<WifiScanEntry> entries) {
            if (entries == null) return this;
            for (WifiScanEntry e : entries) {
                String mac = e.normalizedMac();
                if (mac.isEmpty()) continue;
                accumulator.merge(mac, new double[]{e.rssi(), 1},
                        (old, nw) -> new double[]{old[0] + nw[0], old[1] + nw[1]});
            }
            return this;
        }

        /**
         * Tao WifiFingerprint tu cac ban scan da tich luy.
         * Tra ve fingerprint rong neu khong co du lieu.
         */
        public WifiFingerprint build() {
            Set<String> macSet = new HashSet<>();
            Map<String, Double> avgRssi = new HashMap<>();
            for (Map.Entry<String, double[]> e : accumulator.entrySet()) {
                macSet.add(e.getKey());
                avgRssi.put(e.getKey(), e.getValue()[0] / e.getValue()[1]);
            }
            return new WifiFingerprint(macSet, avgRssi);
        }

        public boolean hasData() {
            return !accumulator.isEmpty();
        }
    }
}

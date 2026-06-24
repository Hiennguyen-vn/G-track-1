package com.example.gps.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WifiFingerprintTest {

    private WifiFingerprint fp(String... macs) {
        WifiFingerprint.Builder builder = new WifiFingerprint.Builder();
        for (int i = 0; i < macs.length; i++) {
            builder.addScan(List.of(new WifiScanEntry(macs[i], -60 - i * 10, 1)));
        }
        return builder.build();
    }

    @Test
    void similarity_identicalSets_returns1() {
        WifiFingerprint a = fp("AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02");
        WifiFingerprint b = fp("AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02");

        assertEquals(1.0, a.jaccardSimilarity(b), 0.001);
        assertEquals(1.0, a.cosineSimilarity(b), 0.001);
    }

    @Test
    void similarity_disjointSets_returns0() {
        WifiFingerprint a = fp("AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02");
        WifiFingerprint b = fp("FF:FF:FF:FF:FF:01", "FF:FF:FF:FF:FF:02");

        assertEquals(0.0, a.jaccardSimilarity(b), 0.001);
        assertEquals(0.0, a.cosineSimilarity(b), 0.001);
    }

    @Test
    void similarity_partialOverlap_returnsCorrectJaccard() {
        // A = {M1, M2, M3}, B = {M2, M3, M4}
        // Intersection = {M2, M3} = 2, Union = {M1, M2, M3, M4} = 4
        // Jaccard = 2/4 = 0.5
        WifiFingerprint a = fp("M1", "M2", "M3");
        WifiFingerprint b = fp("M2", "M3", "M4");

        assertEquals(0.5, a.jaccardSimilarity(b), 0.001);
        assertTrue(a.cosineSimilarity(b) > 0.0);
    }

    @Test
    void similarity_emptyFingerprint_returns0() {
        WifiFingerprint empty = new WifiFingerprint.Builder().build();
        WifiFingerprint nonEmpty = fp("AA:BB:CC:DD:EE:01");

        assertEquals(0.0, empty.cosineSimilarity(nonEmpty), 0.001);
        assertEquals(0.0, nonEmpty.cosineSimilarity(empty), 0.001);
    }

    @Test
    void similarity_withNull_returns0() {
        WifiFingerprint a = fp("AA:BB:CC:DD:EE:01");
        assertEquals(0.0, a.cosineSimilarity(null), 0.001);
    }

    @Test
    void topMacs_returnsSortedByStrongestRssi() {
        WifiFingerprint.Builder builder = new WifiFingerprint.Builder();
        builder.addScan(List.of(
                new WifiScanEntry("WEAK", -95, 1),
                new WifiScanEntry("STRONG", -50, 6),
                new WifiScanEntry("MEDIUM", -75, 3)
        ));
        WifiFingerprint fp = builder.build();

        List<String> top = fp.topMacs(3);
        assertEquals("STRONG", top.get(0));
        assertEquals("MEDIUM", top.get(1));
        assertEquals("WEAK", top.get(2));
    }

    @Test
    void topMacs_limitsToN() {
        WifiFingerprint fp = fp("M1", "M2", "M3", "M4", "M5");
        assertEquals(3, fp.topMacs(3).size());
    }

    @Test
    void merge_combinesFingerprints() {
        WifiFingerprint a = fp("M1", "M2");
        WifiFingerprint b = fp("M2", "M3");

        WifiFingerprint merged = WifiFingerprint.merge(a, b);

        assertEquals(3, merged.size()); // M1, M2, M3
        assertTrue(merged.getMacSet().contains("M1"));
        assertTrue(merged.getMacSet().contains("M2"));
        assertTrue(merged.getMacSet().contains("M3"));
    }

    @Test
    void merge_withNull_returnsOther() {
        WifiFingerprint a = fp("M1");
        assertSame(a, WifiFingerprint.merge(a, null));
        assertSame(a, WifiFingerprint.merge(null, a));
    }

    @Test
    void builder_multipleScans_averagesRssi() {
        WifiFingerprint.Builder builder = new WifiFingerprint.Builder();
        // MAC "M1" scanned twice: -60 and -80 -> avg = -70
        builder.addScan(List.of(new WifiScanEntry("M1", -60, 1)));
        builder.addScan(List.of(new WifiScanEntry("M1", -80, 1)));
        WifiFingerprint fp = builder.build();

        assertEquals(-70.0, fp.getAvgRssi().get("M1"), 0.001);
    }

    @Test
    void normalizedMac_uppercased() {
        WifiFingerprint.Builder builder = new WifiFingerprint.Builder();
        builder.addScan(List.of(new WifiScanEntry("aa:bb:cc:dd:ee:ff", -60, 1)));
        WifiFingerprint fp = builder.build();

        assertTrue(fp.getMacSet().contains("AA:BB:CC:DD:EE:FF"));
    }
}

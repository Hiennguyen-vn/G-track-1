package com.example.gps.algo;

import com.example.gps.model.WifiScanEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WifiParserTest {

    @Test
    void parse_validJson_returnsEntries() {
        String json = "[{\"mac\":\"B8:29:03:38:27:E8\",\"rssi\":-84,\"chn\":8},"
                + "{\"mac\":\"68:9E:29:2A:5A:9C\",\"rssi\":-95,\"chn\":16}]";

        List<WifiScanEntry> entries = WifiParser.parse(json);

        assertEquals(2, entries.size());
        assertEquals("B8:29:03:38:27:E8", entries.get(0).mac());
        assertEquals(-84, entries.get(0).rssi());
        assertEquals(8, entries.get(0).chn());
        assertEquals("68:9E:29:2A:5A:9C", entries.get(1).mac());
        assertEquals(-95, entries.get(1).rssi());
    }

    @Test
    void parse_escapedJson_handlesBackslashes() {
        // Format that comes from JSON-within-JSON (DuLieuWifi field)
        String escaped = "[{\\\"rssi\\\":-70,\\\"mac\\\":\\\"A6:05:D6:DC:95:B2\\\",\\\"chn\\\":1},"
                + "{\\\"rssi\\\":-76,\\\"mac\\\":\\\"C0:74:AD:97:A8:A9\\\",\\\"chn\\\":6}]";

        List<WifiScanEntry> entries = WifiParser.parse(escaped);

        assertEquals(2, entries.size());
        assertEquals("A6:05:D6:DC:95:B2", entries.get(0).mac());
        assertEquals(-70, entries.get(0).rssi());
        assertEquals(1, entries.get(0).chn());
    }

    @Test
    void parse_realWorldData_parsesCorrectly() {
        // Exact format from truong.json
        String real = "[{\"rssi\":-77,\"mac\":\"C0:74:AD:97:A8:A9\",\"chn\":6},"
                + "{\"rssi\":-77,\"mac\":\"28:70:4E:3F:C2:72\",\"chn\":6},"
                + "{\"rssi\":-94,\"mac\":\"C0:74:AD:B8:3B:D1\",\"chn\":1}]";

        List<WifiScanEntry> entries = WifiParser.parse(real);

        assertEquals(3, entries.size());
        // Key fields parsed regardless of JSON key order
        assertEquals("C0:74:AD:97:A8:A9", entries.get(0).mac());
        assertEquals(-77, entries.get(0).rssi());
        assertEquals(6, entries.get(0).chn());
    }

    @Test
    void parse_nullOrEmpty_returnsEmptyList() {
        assertTrue(WifiParser.parse(null).isEmpty());
        assertTrue(WifiParser.parse("").isEmpty());
        assertTrue(WifiParser.parse("  ").isEmpty());
    }

    @Test
    void parse_singleEntry_works() {
        String json = "[{\"rssi\":-100,\"mac\":\"98:C9:BE:D9:9E:38\",\"chn\":2}]";
        List<WifiScanEntry> entries = WifiParser.parse(json);
        assertEquals(1, entries.size());
        assertEquals("98:C9:BE:D9:9E:38", entries.get(0).mac());
        assertEquals(-100, entries.get(0).rssi());
    }
}

package com.example.gps.domain;

import com.example.gps.model.GpsPoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TrackPartitionerTest {

    @Test
    void partition_groupsByMaDoiTuong() {
        GpsPoint a1 = point(21.0, 105.0, 0);
        a1.setMaDoiTuong("device-a");
        GpsPoint a2 = point(21.0, 105.0, 10);
        a2.setMaDoiTuong("device-a");
        GpsPoint b1 = point(21.1, 105.1, 0);
        b1.setMaDoiTuong("device-b");

        List<DeviceTrack> tracks = TrackPartitioner.partition(List.of(a1, b1, a2));

        assertEquals(2, tracks.size());
        assertEquals("device-a", tracks.get(0).deviceId());
        assertEquals(2, tracks.get(0).size());
        assertEquals("device-b", tracks.get(1).deviceId());
        assertEquals(1, tracks.get(1).size());
    }

    @Test
    void partition_nullMaDoiTuong_goesToUnknown() {
        GpsPoint p = point(21.0, 105.0, 0);
        p.setMaDoiTuong(null);
        List<DeviceTrack> tracks = TrackPartitioner.partition(List.of(p));
        assertEquals("unknown", tracks.get(0).deviceId());
    }
}

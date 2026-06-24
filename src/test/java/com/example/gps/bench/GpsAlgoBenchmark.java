package com.example.gps.bench;

import com.example.gps.algo.SpeedOutlierFilter;
import com.example.gps.algo.StayPointClusterer;
import com.example.gps.algo.StayPointDetector;
import com.example.gps.model.GpsPoint;
import com.example.gps.util.GeoUtils;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.example.gps.TestSupport.point;

/**
 * JMH benchmark — chay: {@code mvn -Dtest=GpsAlgoBenchmark test} hoac main().
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 2, time = 1)
@Measurement(iterations = 3, time = 1)
@Fork(1)
public class GpsAlgoBenchmark {

    @State(Scope.Thread)
    public static class BenchData {
        List<GpsPoint> points;
        List<com.example.gps.model.StayPoint> stayPoints;

        @Setup
        public void setup() {
            points = new ArrayList<>();
            for (int i = 0; i < 5000; i++) {
                points.add(point(21.0 + i * 0.00001, 105.0 + i * 0.00001, i * 10L));
            }
            StayPointDetector detector = new StayPointDetector(80.0, 600, true);
            stayPoints = detector.detect(points);
        }
    }

    @Benchmark
    public double haversine() {
        return GeoUtils.haversine(21.0, 105.0, 21.01, 105.01);
    }

    @Benchmark
    public int speedFilter(BenchData data) {
        return new SpeedOutlierFilter(30.0).filter(data.points).size();
    }

    @Benchmark
    public int stayPointDetection(BenchData data) {
        return new StayPointDetector(80.0, 600, true).detect(data.points).size();
    }

    @Benchmark
    public int dbscanClustering(BenchData data) {
        return new StayPointClusterer(100.0, 2).cluster(data.stayPoints).size();
    }

    public static void main(String[] args) throws Exception {
        Options opt = new OptionsBuilder()
                .include(GpsAlgoBenchmark.class.getSimpleName())
                .build();
        new Runner(opt).run();
    }
}

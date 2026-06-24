package com.example.gps.config;

import com.example.gps.algo.AlgorithmTuning;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Cau hinh tham so thuat toan qua {@code application.properties}.
 */
@Component
@ConfigurationProperties(prefix = "pipeline.algorithm")
public class PipelineAlgorithmProperties {

    private double maxAccelerationMps2 = 12.0;
    private double maxHeadingChangeDegPerSec = 120.0;
    private boolean driftFilterEnabled = true;
    private int driftFilterWindow = 5;
    private double driftMaxDisplacementMeters = 25.0;
    private double wifiMergeThreshold = 0.85;
    private int minWifiOverlap = 2;
    private int minWifiApCountForMerge = 3;
    private int maxRouteWaypoints = 200;

    public AlgorithmTuning toTuning() {
        return new AlgorithmTuning(
                maxAccelerationMps2,
                maxHeadingChangeDegPerSec,
                driftFilterEnabled,
                driftFilterWindow,
                driftMaxDisplacementMeters,
                wifiMergeThreshold,
                minWifiOverlap,
                minWifiApCountForMerge,
                maxRouteWaypoints);
    }

    public double getMaxAccelerationMps2() { return maxAccelerationMps2; }
    public void setMaxAccelerationMps2(double v) { this.maxAccelerationMps2 = v; }

    public double getMaxHeadingChangeDegPerSec() { return maxHeadingChangeDegPerSec; }
    public void setMaxHeadingChangeDegPerSec(double v) { this.maxHeadingChangeDegPerSec = v; }

    public boolean isDriftFilterEnabled() { return driftFilterEnabled; }
    public void setDriftFilterEnabled(boolean v) { this.driftFilterEnabled = v; }

    public int getDriftFilterWindow() { return driftFilterWindow; }
    public void setDriftFilterWindow(int v) { this.driftFilterWindow = v; }

    public double getDriftMaxDisplacementMeters() { return driftMaxDisplacementMeters; }
    public void setDriftMaxDisplacementMeters(double v) { this.driftMaxDisplacementMeters = v; }

    public double getWifiMergeThreshold() { return wifiMergeThreshold; }
    public void setWifiMergeThreshold(double v) { this.wifiMergeThreshold = v; }

    public int getMinWifiOverlap() { return minWifiOverlap; }
    public void setMinWifiOverlap(int v) { this.minWifiOverlap = v; }

    public int getMinWifiApCountForMerge() { return minWifiApCountForMerge; }
    public void setMinWifiApCountForMerge(int v) { this.minWifiApCountForMerge = v; }

    public int getMaxRouteWaypoints() { return maxRouteWaypoints; }
    public void setMaxRouteWaypoints(int v) { this.maxRouteWaypoints = v; }
}

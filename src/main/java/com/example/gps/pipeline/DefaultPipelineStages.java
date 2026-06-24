package com.example.gps.pipeline;

import com.example.gps.algo.AccuracyFilter;
import com.example.gps.algo.AlgorithmTuning;
import com.example.gps.algo.FrequentRouteFinder;
import com.example.gps.algo.GpsKalmanSmoother;
import com.example.gps.algo.NoopRouteMatcher;
import com.example.gps.algo.RouteMatcher;
import com.example.gps.algo.SpeedOutlierFilter;
import com.example.gps.algo.StationaryDriftFilter;
import com.example.gps.algo.StayPointClusterer;
import com.example.gps.algo.StayPointDetector;
import com.example.gps.model.FrequentLocation;
import com.example.gps.model.FrequentRoute;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.service.FrequentPlacesPipeline;
import com.example.gps.service.GeocodingService;

import java.util.List;

/**
 * Factory tao bo stage mac dinh tu {@link FrequentPlacesPipeline.Params}.
 */
public final class DefaultPipelineStages {

    private DefaultPipelineStages() {
    }

    public static PointFilterStage accuracyFilter(FrequentPlacesPipeline.Params params) {
        AccuracyFilter filter = new AccuracyFilter(params.maxHdop());
        return input -> new PointFilterStage.Result(filter.filter(input), filter.getRemovedCount());
    }

    public static PointFilterStage speedFilter(FrequentPlacesPipeline.Params params) {
        return speedFilter(params, AlgorithmTuning.defaults());
    }

    public static PointFilterStage speedFilter(FrequentPlacesPipeline.Params params,
                                               AlgorithmTuning tuning) {
        SpeedOutlierFilter filter = new SpeedOutlierFilter(params.maxSpeedMps(), tuning);
        return input -> new PointFilterStage.Result(filter.filter(input), filter.getRemovedCount());
    }

    public static PointFilterStage driftFilter(AlgorithmTuning tuning) {
        if (!tuning.driftFilterEnabled()) {
            return input -> new PointFilterStage.Result(input, 0);
        }
        StationaryDriftFilter filter =
                new StationaryDriftFilter(tuning.driftFilterWindow(), tuning.driftMaxDisplacementMeters());
        return input -> new PointFilterStage.Result(filter.filter(input), filter.getRemovedCount());
    }

    public static TrajectorySmootherStage kalmanSmoother(FrequentPlacesPipeline.Params params) {
        GpsKalmanSmoother smoother =
                new GpsKalmanSmoother(params.kfProcessNoise(), params.kfMeasurementStd());
        return smoother::smooth;
    }

    public static StayPointDetectorStage stayPointDetector(FrequentPlacesPipeline.Params params) {
        StayPointDetector detector = new StayPointDetector(
                params.spDistMeters(),
                params.spTimeSeconds(),
                params.useSlidingCentroid());
        return detector::detect;
    }

    public static PlaceClustererStage dbscanClusterer(FrequentPlacesPipeline.Params params) {
        return dbscanClusterer(params, AlgorithmTuning.defaults());
    }

    public static PlaceClustererStage dbscanClusterer(FrequentPlacesPipeline.Params params,
                                                      AlgorithmTuning tuning) {
        StayPointClusterer clusterer =
                new StayPointClusterer(params.dbscanEpsMeters(), params.dbscanMinPts(), tuning);
        return clusterer::cluster;
    }

    public static RouteExtractorStage frequentRouteFinder() {
        return frequentRouteFinder(new NoopRouteMatcher(), AlgorithmTuning.defaults());
    }

    public static RouteExtractorStage frequentRouteFinder(RouteMatcher matcher,
                                                          AlgorithmTuning tuning) {
        FrequentRouteFinder finder = new FrequentRouteFinder(matcher, tuning);
        return finder::find;
    }

    public static LocationEnricherStage geocodingEnricher(GeocodingService geocodingService) {
        if (geocodingService == null) {
            return locations -> { };
        }
        return locations -> {
            for (FrequentLocation loc : locations) {
                String label = geocodingService.reverseGeocode(loc.getLat(), loc.getLon());
                if (label != null) {
                    loc.setLabel(label);
                }
            }
        };
    }

    /** Bo stage day du cho pipeline batch hien tai. */
    public record StageBundle(
            PointFilterStage accuracyFilter,
            PointFilterStage speedFilter,
            PointFilterStage driftFilter,
            TrajectorySmootherStage smoother,
            StayPointDetectorStage stayDetector,
            PlaceClustererStage clusterer,
            RouteExtractorStage routeExtractor,
            LocationEnricherStage enricher) {
    }

    public static StageBundle fromParams(FrequentPlacesPipeline.Params params,
                                         GeocodingService geocodingService) {
        return fromParams(params, AlgorithmTuning.defaults(), new NoopRouteMatcher(), geocodingService);
    }

    public static StageBundle fromParams(FrequentPlacesPipeline.Params params,
                                         AlgorithmTuning tuning,
                                         RouteMatcher routeMatcher,
                                         GeocodingService geocodingService) {
        return new StageBundle(
                accuracyFilter(params),
                speedFilter(params, tuning),
                driftFilter(tuning),
                kalmanSmoother(params),
                stayPointDetector(params),
                dbscanClusterer(params, tuning),
                frequentRouteFinder(routeMatcher, tuning),
                geocodingEnricher(geocodingService));
    }
}

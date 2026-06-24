package com.example.gps.infra.persistence;

import com.example.gps.model.FrequentLocation;
import com.example.gps.model.FrequentRoute;
import com.example.gps.model.GpsPoint;
import com.example.gps.model.StayPoint;
import com.example.gps.service.FrequentPlacesPipeline;
import com.example.gps.util.GeoUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Luu va truy van ket qua pipeline qua PostgreSQL / PostGIS.
 */
public class JdbcTrackPersistence implements TrackPersistence {

    private static final UUID UNKNOWN_SUBJECT = UUID.fromString("00000000-0000-0000-0000-000000000000");
    private static final TypeReference<List<double[]>> PATH_TYPE = new TypeReference<>() {};

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final boolean postgisAvailable;

    public JdbcTrackPersistence(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.postgisAvailable = detectPostgis();
    }

    private boolean detectPostgis() {
        try {
            Boolean found = jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'postgis')",
                    Boolean.class);
            return Boolean.TRUE.equals(found);
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public void saveRawPoints(String deviceKey, List<GpsPoint> rawPoints) {
        if (rawPoints == null || rawPoints.isEmpty()) {
            return;
        }
        String key = DeviceKeyResolver.normalize(deviceKey);
        Optional<UUID> uuid = DeviceKeyResolver.toUuid(key);

        String sql = """
                INSERT INTO gps_raw (
                    ma_thiet_bi_kich_hoat, ma_don_vi_hc, imei, vi_do, kinh_do, thoi_gian,
                    do_cao, van_toc, so_buoc_chan, trang_thai_nguoi, acc, ma_cell, tac,
                    ma_doi_tuong, device_key, hdop, du_lieu_wifi, sai_so_wifi
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::uuid, ?, ?, ?, ?)
                ON CONFLICT (imei, thoi_gian) DO NOTHING
                """;

        jdbc.batchUpdate(sql, rawPoints, rawPoints.size(), (ps, point) -> {
            ps.setObject(1, parseUuid(point.getMaThietBiKichHoat()));
            ps.setString(2, point.getMaDonViHC());
            ps.setString(3, point.getImei());
            ps.setDouble(4, point.getViDo());
            ps.setDouble(5, point.getKinhDo());
            ps.setTimestamp(6, toTimestamp(point.getThoiGian()));
            ps.setObject(7, point.getDoCao());
            ps.setObject(8, point.getVanTocRaw());
            ps.setInt(9, point.getSoBuocChan());
            ps.setInt(10, point.getTrangThaiNguoi());
            ps.setInt(11, point.getAcc());
            ps.setString(12, point.getMaCell());
            ps.setString(13, point.getTac());
            if (uuid.isPresent()) {
                ps.setObject(14, uuid.get());
            } else {
                ps.setObject(14, parseUuid(point.getMaDoiTuong()));
            }
            ps.setString(15, key);
            ps.setObject(16, point.getHdop());
            ps.setString(17, point.getDuLieuWifi());
            ps.setObject(18, point.getSaiSoWifi());
        });
    }

    @Override
    @Transactional
    public long materializePipelineResult(String deviceKey,
                                          FrequentPlacesPipeline.Result result,
                                          String vehicleProfile) {
        String key = DeviceKeyResolver.normalize(deviceKey);
        Optional<UUID> uuid = DeviceKeyResolver.toUuid(key);

        UUID runUuid = result.pipelineRunId() == null
                ? UUID.randomUUID()
                : UUID.fromString(result.pipelineRunId());

        Long runId = jdbc.queryForObject("""
                INSERT INTO pipeline_runs (
                    device_key, raw_count, stay_point_count, location_count, route_count,
                    vehicle_profile, pipeline_run_uuid
                ) VALUES (?, ?, ?, ?, ?, ?, ?::uuid)
                RETURNING id
                """,
                Long.class,
                key,
                result.rawCount(),
                result.stayPoints().size(),
                result.locations().size(),
                result.routes().size(),
                vehicleProfile,
                runUuid);

        jdbc.update("DELETE FROM stay_points WHERE device_key = ? AND pipeline_run_id IS DISTINCT FROM ?",
                key, runId);
        insertStayPoints(key, uuid, runId, result.stayPoints());
        upsertFrequentLocations(key, uuid, runId, result.locations());
        upsertFrequentRoutes(key, runId, result.routes());
        return runId == null ? -1L : runId;
    }

    @Override
    public List<StoredFrequentLocation> findLocationsByDevice(String deviceKey) {
        String key = DeviceKeyResolver.normalize(deviceKey);
        return jdbc.query("""
                SELECT id, device_key, cluster_id, lat, lon, visit_count, total_dwell_minutes,
                       first_seen, last_seen, label, dominant_ma_cell, dominant_tac,
                       average_stay_confidence, signal_quality_score
                FROM frequent_locations
                WHERE device_key = ?
                ORDER BY visit_count DESC
                """, locationRowMapper(null), key);
    }

    @Override
    public List<StoredFrequentLocation> findNearbyLocations(String deviceKey,
                                                            double lat,
                                                            double lon,
                                                            double radiusMeters) {
        String key = DeviceKeyResolver.normalize(deviceKey);
        if (postgisAvailable) {
            return jdbc.query("""
                    SELECT fl.id, fl.device_key, fl.cluster_id, fl.lat, fl.lon,
                           fl.visit_count, fl.total_dwell_minutes, fl.first_seen, fl.last_seen, fl.label,
                           ST_Distance(fl.geom, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS distance_m
                    FROM frequent_locations fl
                    WHERE fl.device_key = ?
                      AND fl.geom IS NOT NULL
                      AND ST_DWithin(
                            fl.geom,
                            ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography,
                            ?
                      )
                    ORDER BY distance_m ASC
                    """, locationRowMapper("distance_m"), lon, lat, key, lon, lat, radiusMeters);
        }

        return findLocationsByDevice(key).stream()
                .map(loc -> new StoredFrequentLocation(
                        loc.id(), loc.deviceKey(), loc.clusterId(), loc.lat(), loc.lon(),
                        loc.visitCount(), loc.totalDwellMinutes(), loc.firstSeen(), loc.lastSeen(),
                        loc.label(), loc.dominantMaCell(), loc.dominantTac(),
                        loc.averageStayConfidence(), loc.signalQualityScore(),
                        GeoUtils.haversine(lat, lon, loc.lat(), loc.lon())))
                .filter(loc -> loc.distanceMeters() <= radiusMeters)
                .sorted(Comparator.comparingDouble(StoredFrequentLocation::distanceMeters))
                .toList();
    }

    @Override
    public List<StoredFrequentRoute> findRoutesByDevice(String deviceKey) {
        String key = DeviceKeyResolver.normalize(deviceKey);
        return jdbc.query("""
                SELECT id, device_key, from_cluster_id, to_cluster_id,
                       from_lat, from_lon, to_lat, to_lon,
                       frequency, total_path_points, path_json,
                       map_matched, confidence, radio_continuity_score, materialized_at
                FROM frequent_routes
                WHERE device_key = ?
                ORDER BY frequency DESC
                """, routeRowMapper(), key);
    }

    @Override
    public Optional<Long> latestRunId(String deviceKey) {
        String key = DeviceKeyResolver.normalize(deviceKey);
        List<Long> ids = jdbc.query("""
                SELECT id FROM pipeline_runs
                WHERE device_key = ?
                ORDER BY created_at DESC
                LIMIT 1
                """, (rs, rowNum) -> rs.getLong("id"), key);
        return ids.isEmpty() ? Optional.empty() : Optional.of(ids.get(0));
    }

    private void insertStayPoints(String deviceKey, Optional<UUID> uuid,
                                  Long runId, List<StayPoint> stayPoints) {
        if (stayPoints.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO stay_points (
                    ma_doi_tuong, device_key, lat, lon, arrival, departure,
                    dwell_seconds, num_points, dominant_ma_cell, dominant_tac,
                    confidence, signal_quality_score, dispersion_meters,
                    cluster_id, pipeline_run_id
                ) VALUES (?::uuid, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?)
                """;
        jdbc.batchUpdate(sql, stayPoints, stayPoints.size(), (ps, sp) -> {
            ps.setObject(1, uuid.orElse(UNKNOWN_SUBJECT));
            ps.setString(2, deviceKey);
            ps.setDouble(3, sp.getLat());
            ps.setDouble(4, sp.getLon());
            ps.setTimestamp(5, toTimestamp(sp.getArrival()));
            ps.setTimestamp(6, toTimestamp(sp.getDeparture()));
            ps.setLong(7, sp.getDwell().getSeconds());
            ps.setInt(8, sp.getNumPoints());
            ps.setString(9, sp.getDominantMaCell());
            ps.setString(10, sp.getDominantTac());
            ps.setDouble(11, sp.getConfidence());
            ps.setDouble(12, sp.getSignalQualityScore());
            ps.setDouble(13, sp.getDispersionMeters());
            ps.setObject(14, runId);
        });
    }

    private void upsertFrequentLocations(String deviceKey,
                                       Optional<UUID> uuid,
                                       Long runId,
                                       List<FrequentLocation> locations) {
        if (locations.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO frequent_locations (
                    ma_doi_tuong, device_key, cluster_id, lat, lon,
                    visit_count, total_dwell_minutes, first_seen, last_seen, label,
                    dominant_ma_cell, dominant_tac, average_stay_confidence, signal_quality_score,
                    pipeline_run_id
                ) VALUES (?::uuid, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (device_key, cluster_id) DO UPDATE SET
                    lat = EXCLUDED.lat,
                    lon = EXCLUDED.lon,
                    visit_count = EXCLUDED.visit_count,
                    total_dwell_minutes = EXCLUDED.total_dwell_minutes,
                    first_seen = LEAST(frequent_locations.first_seen, EXCLUDED.first_seen),
                    last_seen = GREATEST(frequent_locations.last_seen, EXCLUDED.last_seen),
                    label = COALESCE(EXCLUDED.label, frequent_locations.label),
                    dominant_ma_cell = COALESCE(EXCLUDED.dominant_ma_cell, frequent_locations.dominant_ma_cell),
                    dominant_tac = COALESCE(EXCLUDED.dominant_tac, frequent_locations.dominant_tac),
                    average_stay_confidence = EXCLUDED.average_stay_confidence,
                    signal_quality_score = EXCLUDED.signal_quality_score,
                    pipeline_run_id = EXCLUDED.pipeline_run_id
                """;
        jdbc.batchUpdate(sql, locations, locations.size(), (ps, loc) -> {
            ps.setObject(1, uuid.orElse(UNKNOWN_SUBJECT));
            ps.setString(2, deviceKey);
            ps.setInt(3, loc.getClusterId());
            ps.setDouble(4, loc.getLat());
            ps.setDouble(5, loc.getLon());
            ps.setInt(6, loc.getVisitCount());
            ps.setLong(7, loc.getTotalDwellMinutes());
            ps.setTimestamp(8, toTimestamp(loc.getFirstSeen()));
            ps.setTimestamp(9, toTimestamp(loc.getLastSeen()));
            ps.setString(10, loc.getLabel());
            ps.setString(11, loc.getDominantMaCell());
            ps.setString(12, loc.getDominantTac());
            ps.setDouble(13, loc.getAverageStayConfidence());
            ps.setDouble(14, loc.getSignalQualityScore());
            ps.setObject(15, runId);
        });
    }

    private void upsertFrequentRoutes(String deviceKey, Long runId, List<FrequentRoute> routes) {
        if (routes.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO frequent_routes (
                    device_key, from_cluster_id, to_cluster_id,
                    from_lat, from_lon, to_lat, to_lon,
                    frequency, total_path_points, path_json,
                    map_matched, confidence, radio_continuity_score, pipeline_run_id
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)
                ON CONFLICT (device_key, from_cluster_id, to_cluster_id) DO UPDATE SET
                    from_lat = EXCLUDED.from_lat,
                    from_lon = EXCLUDED.from_lon,
                    to_lat = EXCLUDED.to_lat,
                    to_lon = EXCLUDED.to_lon,
                    frequency = EXCLUDED.frequency,
                    total_path_points = EXCLUDED.total_path_points,
                    path_json = EXCLUDED.path_json,
                    map_matched = EXCLUDED.map_matched,
                    confidence = EXCLUDED.confidence,
                    radio_continuity_score = EXCLUDED.radio_continuity_score,
                    pipeline_run_id = EXCLUDED.pipeline_run_id,
                    materialized_at = now()
                """;
        List<Object[]> batch = new ArrayList<>();
        for (FrequentRoute route : routes) {
            batch.add(new Object[]{
                    deviceKey,
                    route.getFromClusterId(),
                    route.getToClusterId(),
                    route.getFromLat(),
                    route.getFromLon(),
                    route.getToLat(),
                    route.getToLon(),
                    route.getFrequency(),
                    route.getTotalPathPoints(),
                    toPathJson(route.getPath()),
                    route.isMapMatched(),
                    route.getConfidence(),
                    route.getRadioContinuityScore(),
                    runId
            });
        }
        jdbc.batchUpdate(sql, batch);
    }

    private String toPathJson(List<double[]> path) {
        try {
            return objectMapper.writeValueAsString(path);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Khong the serialize route path", ex);
        }
    }

    private List<double[]> parsePath(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, PATH_TYPE);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Khong the parse route path", ex);
        }
    }

    private RowMapper<StoredFrequentLocation> locationRowMapper(String distanceColumn) {
        return (rs, rowNum) -> new StoredFrequentLocation(
                rs.getLong("id"),
                rs.getString("device_key"),
                rs.getInt("cluster_id"),
                rs.getDouble("lat"),
                rs.getDouble("lon"),
                rs.getInt("visit_count"),
                rs.getLong("total_dwell_minutes"),
                toOffsetDateTime(rs.getTimestamp("first_seen")),
                toOffsetDateTime(rs.getTimestamp("last_seen")),
                rs.getString("label"),
                rs.getString("dominant_ma_cell"),
                rs.getString("dominant_tac"),
                getNullableDouble(rs, "average_stay_confidence"),
                getNullableDouble(rs, "signal_quality_score"),
                distanceColumn == null ? null : rs.getDouble(distanceColumn));
    }

    private RowMapper<StoredFrequentRoute> routeRowMapper() {
        return (rs, rowNum) -> new StoredFrequentRoute(
                rs.getLong("id"),
                rs.getString("device_key"),
                rs.getInt("from_cluster_id"),
                rs.getInt("to_cluster_id"),
                rs.getDouble("from_lat"),
                rs.getDouble("from_lon"),
                rs.getDouble("to_lat"),
                rs.getDouble("to_lon"),
                rs.getInt("frequency"),
                rs.getInt("total_path_points"),
                parsePath(rs.getString("path_json")),
                rs.getBoolean("map_matched"),
                getNullableDouble(rs, "confidence"),
                getNullableDouble(rs, "radio_continuity_score"),
                toOffsetDateTime(rs.getTimestamp("materialized_at")));
    }

    private static Timestamp toTimestamp(OffsetDateTime time) {
        return time == null ? null : Timestamp.from(time.toInstant());
    }

    private static OffsetDateTime toOffsetDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant().atOffset(ZoneOffset.UTC);
    }

    private static Double getNullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

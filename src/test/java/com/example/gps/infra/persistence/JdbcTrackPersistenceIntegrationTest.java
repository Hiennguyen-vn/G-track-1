package com.example.gps.infra.persistence;

import com.example.gps.service.FrequentPlacesPipeline;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration test PostgreSQL — bat bang bien moi truong {@code RUN_TESTCONTAINERS=true}.
 *
 * <p>Vi du: {@code RUN_TESTCONTAINERS=true mvn -Dtest=JdbcTrackPersistenceIntegrationTest test}</p>
 */
@Testcontainers
@EnabledIfEnvironmentVariable(named = "RUN_TESTCONTAINERS", matches = "true")
class JdbcTrackPersistenceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("gtrack")
            .withUsername("gtrack")
            .withPassword("gtrack");

    @Test
    void materialize_upsertsAndReturnsRunId() {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setUrl(postgres.getJdbcUrl());
        ds.setUsername(postgres.getUsername());
        ds.setPassword(postgres.getPassword());

        JdbcTemplate jdbc = new JdbcTemplate(ds);
        jdbc.execute("""
                CREATE TABLE pipeline_runs (
                    id BIGSERIAL PRIMARY KEY,
                    device_key VARCHAR(64) NOT NULL,
                    raw_count INT NOT NULL,
                    stay_point_count INT NOT NULL,
                    location_count INT NOT NULL,
                    route_count INT NOT NULL,
                    vehicle_profile VARCHAR(32),
                    pipeline_run_uuid UUID,
                    created_at TIMESTAMPTZ DEFAULT now()
                );
                CREATE TABLE stay_points (
                    id BIGSERIAL PRIMARY KEY,
                    ma_doi_tuong UUID,
                    device_key VARCHAR(64),
                    lat DOUBLE PRECISION,
                    lon DOUBLE PRECISION,
                    arrival TIMESTAMPTZ,
                    departure TIMESTAMPTZ,
                    dwell_seconds BIGINT,
                    num_points INT,
                    cluster_id INT,
                    pipeline_run_id BIGINT
                );
                CREATE TABLE frequent_locations (
                    id BIGSERIAL PRIMARY KEY,
                    ma_doi_tuong UUID,
                    device_key VARCHAR(64),
                    cluster_id INT,
                    lat DOUBLE PRECISION,
                    lon DOUBLE PRECISION,
                    visit_count INT,
                    total_dwell_minutes BIGINT,
                    first_seen TIMESTAMPTZ,
                    last_seen TIMESTAMPTZ,
                    label TEXT,
                    pipeline_run_id BIGINT,
                    UNIQUE (device_key, cluster_id)
                );
                CREATE TABLE frequent_routes (
                    id BIGSERIAL PRIMARY KEY,
                    device_key VARCHAR(64) NOT NULL,
                    from_cluster_id INT,
                    to_cluster_id INT,
                    from_lat DOUBLE PRECISION,
                    from_lon DOUBLE PRECISION,
                    to_lat DOUBLE PRECISION,
                    to_lon DOUBLE PRECISION,
                    frequency INT,
                    total_path_points INT,
                    path_json JSONB,
                    map_matched BOOLEAN DEFAULT false,
                    confidence DOUBLE PRECISION,
                    pipeline_run_id BIGINT,
                    materialized_at TIMESTAMPTZ DEFAULT now(),
                    UNIQUE (device_key, from_cluster_id, to_cluster_id)
                );
                """);

        JdbcTrackPersistence persistence = new JdbcTrackPersistence(jdbc, new ObjectMapper());
        List<com.example.gps.model.GpsPoint> pts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            pts.add(point(21.0, 105.0, i * 60L));
        }
        FrequentPlacesPipeline.Result result =
                new FrequentPlacesPipeline(FrequentPlacesPipeline.Params.defaults()).run(pts);

        long runId = persistence.materializePipelineResult("device-tc", result, "MAC_DINH");
        assertTrue(runId > 0);
        assertTrue(persistence.latestRunId("device-tc").isPresent());
    }
}

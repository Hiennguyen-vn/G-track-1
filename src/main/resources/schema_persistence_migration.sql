-- =====================================================================
--  Phase 3: Persistence migration (PostgreSQL + PostGIS)
--  Chay sau schema_postgis.sql hoac schema.sql
-- =====================================================================

BEGIN;

-- device_key VARCHAR de ho tro ca UUID va "unknown" / custom id
ALTER TABLE gps_raw
    ADD COLUMN IF NOT EXISTS device_key VARCHAR(64);

ALTER TABLE gps_raw
    ADD COLUMN IF NOT EXISTS hdop DOUBLE PRECISION;

ALTER TABLE gps_raw
    ADD COLUMN IF NOT EXISTS du_lieu_wifi TEXT;

ALTER TABLE gps_raw
    ADD COLUMN IF NOT EXISTS sai_so_wifi DOUBLE PRECISION;

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS device_key VARCHAR(64);

ALTER TABLE frequent_locations
    ADD COLUMN IF NOT EXISTS device_key VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_gps_raw_device_key
    ON gps_raw (device_key, thoi_gian);

CREATE INDEX IF NOT EXISTS idx_stay_points_device_key
    ON stay_points (device_key, arrival);

CREATE INDEX IF NOT EXISTS idx_freq_loc_device_key
    ON frequent_locations (device_key, visit_count DESC);

-- =====================================================================
-- Frequent routes (materialized output)
-- =====================================================================
CREATE TABLE IF NOT EXISTS frequent_routes (
    id                  BIGSERIAL PRIMARY KEY,
    device_key          VARCHAR(64)     NOT NULL,
    from_cluster_id     INTEGER         NOT NULL,
    to_cluster_id       INTEGER         NOT NULL,
    from_lat            DOUBLE PRECISION NOT NULL,
    from_lon            DOUBLE PRECISION NOT NULL,
    to_lat              DOUBLE PRECISION NOT NULL,
    to_lon              DOUBLE PRECISION NOT NULL,
    frequency           INTEGER         NOT NULL,
    total_path_points   INTEGER         NOT NULL,
    path_json           JSONB           NOT NULL,
    materialized_at     TIMESTAMPTZ     NOT NULL DEFAULT now(),
    CONSTRAINT uq_frequent_route UNIQUE (device_key, from_cluster_id, to_cluster_id)
);

CREATE INDEX IF NOT EXISTS idx_frequent_routes_device
    ON frequent_routes (device_key, frequency DESC);

-- =====================================================================
-- Pipeline run log (audit / re-materialization)
-- =====================================================================
CREATE TABLE IF NOT EXISTS pipeline_runs (
    id                  BIGSERIAL PRIMARY KEY,
    device_key          VARCHAR(64)     NOT NULL,
    raw_count           INTEGER         NOT NULL,
    stay_point_count    INTEGER         NOT NULL,
    location_count      INTEGER         NOT NULL,
    route_count         INTEGER         NOT NULL,
    vehicle_profile     VARCHAR(32),
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_pipeline_runs_device
    ON pipeline_runs (device_key, created_at DESC);

-- Phase 3b: versioning / upsert support
ALTER TABLE pipeline_runs
    ADD COLUMN IF NOT EXISTS pipeline_run_uuid UUID;

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS pipeline_run_id BIGINT REFERENCES pipeline_runs(id);

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS dominant_ma_cell VARCHAR(64);

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS dominant_tac VARCHAR(64);

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS confidence DOUBLE PRECISION;

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS signal_quality_score DOUBLE PRECISION;

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS dispersion_meters DOUBLE PRECISION;

ALTER TABLE frequent_locations
    ADD COLUMN IF NOT EXISTS pipeline_run_id BIGINT REFERENCES pipeline_runs(id);

ALTER TABLE frequent_locations
    ADD COLUMN IF NOT EXISTS dominant_ma_cell VARCHAR(64);

ALTER TABLE frequent_locations
    ADD COLUMN IF NOT EXISTS dominant_tac VARCHAR(64);

ALTER TABLE frequent_locations
    ADD COLUMN IF NOT EXISTS average_stay_confidence DOUBLE PRECISION;

ALTER TABLE frequent_locations
    ADD COLUMN IF NOT EXISTS signal_quality_score DOUBLE PRECISION;

ALTER TABLE frequent_routes
    ADD COLUMN IF NOT EXISTS pipeline_run_id BIGINT REFERENCES pipeline_runs(id);

ALTER TABLE frequent_routes
    ADD COLUMN IF NOT EXISTS map_matched BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE frequent_routes
    ADD COLUMN IF NOT EXISTS confidence DOUBLE PRECISION;

ALTER TABLE frequent_routes
    ADD COLUMN IF NOT EXISTS radio_continuity_score DOUBLE PRECISION;

-- Upsert key cho frequent_locations (neu chua co)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'uq_freq_loc_device_cluster'
    ) THEN
        ALTER TABLE frequent_locations
            ADD CONSTRAINT uq_freq_loc_device_cluster UNIQUE (device_key, cluster_id);
    END IF;
END $$;

COMMIT;

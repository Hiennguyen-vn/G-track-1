-- =====================================================================
--  Migration: Nang cap co so du lieu HIEN CO -> PostGIS
--  (Danh cho co so du lieu da tao tu schema.sql khong co PostGIS)
-- =====================================================================
--  Chay file nay neu ban da co du lieu trong gps_raw, stay_points hoac
--  frequent_locations va muon nang cap len dung PostGIS.
--
--  Dat biet: Chay trong transaction de co the ROLLBACK neu co loi.
-- =====================================================================

BEGIN;

-- =====================================================================
-- Buoc 1: Kich hoat PostGIS extension
-- =====================================================================
CREATE EXTENSION IF NOT EXISTS postgis;

-- =====================================================================
-- Buoc 2: Them cot geom vao cac bang hien co
-- =====================================================================
ALTER TABLE gps_raw
    ADD COLUMN IF NOT EXISTS geom GEOGRAPHY(Point, 4326);

ALTER TABLE stay_points
    ADD COLUMN IF NOT EXISTS geom GEOGRAPHY(Point, 4326);

ALTER TABLE frequent_locations
    ADD COLUMN IF NOT EXISTS geom GEOGRAPHY(Point, 4326);

-- =====================================================================
-- Buoc 3: Backfill du lieu cu (cap nhat geom tu lat/lon hien co)
-- =====================================================================

-- Backfill gps_raw (co the mat nhieu thoi gian neu bang lon)
-- Goi y: them LIMIT hoac chia theo thoi_gian neu bang qua lon
UPDATE gps_raw
SET geom = ST_SetSRID(ST_MakePoint(kinh_do, vi_do), 4326)::geography
WHERE geom IS NULL;

-- Backfill stay_points
UPDATE stay_points
SET geom = ST_SetSRID(ST_MakePoint(lon, lat), 4326)::geography
WHERE geom IS NULL;

-- Backfill frequent_locations
UPDATE frequent_locations
SET geom = ST_SetSRID(ST_MakePoint(lon, lat), 4326)::geography
WHERE geom IS NULL;

-- =====================================================================
-- Buoc 4: Them GIST index cho cac bang
-- =====================================================================
CREATE INDEX IF NOT EXISTS idx_gps_raw_geom
    ON gps_raw USING GIST (geom);

CREATE INDEX IF NOT EXISTS idx_stay_points_geom
    ON stay_points USING GIST (geom);

CREATE INDEX IF NOT EXISTS idx_freq_loc_geom
    ON frequent_locations USING GIST (geom);

-- =====================================================================
-- Buoc 5: Tao triggers tu dong cap nhat geom khi INSERT/UPDATE
-- =====================================================================

CREATE OR REPLACE FUNCTION trg_gps_raw_update_geom()
RETURNS TRIGGER AS $$
BEGIN
    NEW.geom = ST_SetSRID(ST_MakePoint(NEW.kinh_do, NEW.vi_do), 4326)::geography;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE TRIGGER gps_raw_geom_trigger
    BEFORE INSERT OR UPDATE OF vi_do, kinh_do ON gps_raw
    FOR EACH ROW EXECUTE FUNCTION trg_gps_raw_update_geom();

---

CREATE OR REPLACE FUNCTION trg_stay_points_update_geom()
RETURNS TRIGGER AS $$
BEGIN
    NEW.geom = ST_SetSRID(ST_MakePoint(NEW.lon, NEW.lat), 4326)::geography;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE TRIGGER stay_points_geom_trigger
    BEFORE INSERT OR UPDATE OF lat, lon ON stay_points
    FOR EACH ROW EXECUTE FUNCTION trg_stay_points_update_geom();

---

CREATE OR REPLACE FUNCTION trg_frequent_locations_update_geom()
RETURNS TRIGGER AS $$
BEGIN
    NEW.geom = ST_SetSRID(ST_MakePoint(NEW.lon, NEW.lat), 4326)::geography;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE TRIGGER frequent_locations_geom_trigger
    BEFORE INSERT OR UPDATE OF lat, lon ON frequent_locations
    FOR EACH ROW EXECUTE FUNCTION trg_frequent_locations_update_geom();

-- =====================================================================
-- Buoc 6: Tao ham truy van khong gian tien ich
-- =====================================================================

CREATE OR REPLACE FUNCTION find_nearby_frequent_locations(
    p_lat        DOUBLE PRECISION,
    p_lon        DOUBLE PRECISION,
    p_radius_m   DOUBLE PRECISION DEFAULT 500.0,
    p_doi_tuong  UUID             DEFAULT NULL
)
RETURNS TABLE (
    id                  BIGINT,
    ma_doi_tuong        UUID,
    cluster_id          INTEGER,
    lat                 DOUBLE PRECISION,
    lon                 DOUBLE PRECISION,
    visit_count         INTEGER,
    total_dwell_minutes BIGINT,
    label               VARCHAR,
    distance_meters     DOUBLE PRECISION
)
LANGUAGE SQL STABLE AS $$
    SELECT
        fl.id,
        fl.ma_doi_tuong,
        fl.cluster_id,
        fl.lat,
        fl.lon,
        fl.visit_count,
        fl.total_dwell_minutes,
        fl.label,
        ST_Distance(fl.geom,
            ST_SetSRID(ST_MakePoint(p_lon, p_lat), 4326)::geography
        ) AS distance_meters
    FROM frequent_locations fl
    WHERE
        ST_DWithin(
            fl.geom,
            ST_SetSRID(ST_MakePoint(p_lon, p_lat), 4326)::geography,
            p_radius_m
        )
        AND (p_doi_tuong IS NULL OR fl.ma_doi_tuong = p_doi_tuong)
    ORDER BY distance_meters ASC;
$$;

-- =====================================================================
-- Xac nhan va ket thuc transaction
-- =====================================================================
COMMIT;

-- =====================================================================
-- Kiem tra sau migration:
-- =====================================================================
-- SELECT COUNT(*) FROM gps_raw WHERE geom IS NULL;           -- Nen = 0
-- SELECT COUNT(*) FROM stay_points WHERE geom IS NULL;       -- Nen = 0
-- SELECT COUNT(*) FROM frequent_locations WHERE geom IS NULL; -- Nen = 0
--
-- Test truy van khong gian:
-- SELECT * FROM find_nearby_frequent_locations(21.028, 105.854, 1000.0);
-- =====================================================================

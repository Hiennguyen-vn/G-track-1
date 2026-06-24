-- =====================================================================
--  Schema PostgreSQL voi PostGIS cho "Tim diem thuong den" tu du lieu GPS
--  (DU LIEU MO PHONG / AN DANH - dung cho hoc tap, kiem thu thuat toan)
-- =====================================================================
--  DUNG FILE NAY CHO: Moi truong production hoac staging co cai PostGIS.
--  Dung schema.sql (khong PostGIS) cho: dev/test/in-memory.
--
--  Yeu cau: PostgreSQL >= 12, PostGIS >= 3.0
-- =====================================================================

-- Kich hoat extension PostGIS (can quyen superuser)
CREATE EXTENSION IF NOT EXISTS postgis;

-- =====================================================================
-- 1) Du lieu GPS tho (raw)
-- =====================================================================
CREATE TABLE IF NOT EXISTS gps_raw (
    id                   BIGSERIAL PRIMARY KEY,
    ma_thiet_bi_kich_hoat UUID,
    ma_don_vi_hc         VARCHAR(16),
    imei                 VARCHAR(32),
    vi_do                DOUBLE PRECISION NOT NULL,   -- latitude
    kinh_do              DOUBLE PRECISION NOT NULL,   -- longitude
    thoi_gian            TIMESTAMPTZ      NOT NULL,
    do_cao               DOUBLE PRECISION DEFAULT 0,
    van_toc              DOUBLE PRECISION DEFAULT 0,
    so_buoc_chan         INTEGER          DEFAULT 0,
    trang_thai_nguoi     SMALLINT         DEFAULT 0,
    acc                  SMALLINT         DEFAULT 0,
    ma_cell              VARCHAR(32),
    tac                  VARCHAR(32),
    ma_doi_tuong         UUID,

    -- PostGIS: diem dia ly tren mat cau WGS84 (chinh xac hon GEOMETRY)
    -- Su dung GEOGRAPHY de ST_DWithin/ST_Distance tinh bang MET truc tiep
    geom                 GEOGRAPHY(Point, 4326)
);

-- Index thuong: truy van theo doi tuong + thoi gian
CREATE INDEX IF NOT EXISTS idx_gps_raw_doituong_thoigian
    ON gps_raw (ma_doi_tuong, thoi_gian);

-- Tranh trung lap ban ghi (1 thiet bi, 1 moc thoi gian)
CREATE UNIQUE INDEX IF NOT EXISTS uq_gps_raw_imei_thoigian
    ON gps_raw (imei, thoi_gian);

-- PostGIS: GIST index de truy van khong gian hieu nang cao
CREATE INDEX IF NOT EXISTS idx_gps_raw_geom
    ON gps_raw USING GIST (geom);

-- Trigger: tu dong sinh geom tu lat/lon khi INSERT hoac UPDATE
CREATE OR REPLACE FUNCTION trg_gps_raw_update_geom()
RETURNS TRIGGER AS $$
BEGIN
    -- ST_MakePoint(lon, lat) luu y: thu tu la (kinh_do, vi_do)
    NEW.geom = ST_SetSRID(ST_MakePoint(NEW.kinh_do, NEW.vi_do), 4326)::geography;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE TRIGGER gps_raw_geom_trigger
    BEFORE INSERT OR UPDATE OF vi_do, kinh_do ON gps_raw
    FOR EACH ROW EXECUTE FUNCTION trg_gps_raw_update_geom();

-- =====================================================================
-- 2) Diem dung (stay points)
-- =====================================================================
CREATE TABLE IF NOT EXISTS stay_points (
    id              BIGSERIAL PRIMARY KEY,
    ma_doi_tuong    UUID            NOT NULL,
    lat             DOUBLE PRECISION NOT NULL,
    lon             DOUBLE PRECISION NOT NULL,
    arrival         TIMESTAMPTZ      NOT NULL,
    departure       TIMESTAMPTZ      NOT NULL,
    dwell_seconds   BIGINT           NOT NULL,
    num_points      INTEGER          NOT NULL,
    dominant_ma_cell VARCHAR(64),
    dominant_tac    VARCHAR(64),
    confidence      DOUBLE PRECISION,
    signal_quality_score DOUBLE PRECISION,
    dispersion_meters DOUBLE PRECISION,
    cluster_id      INTEGER,                       -- gan sau khi gom cum (NULL = chua/noise)
    created_at      TIMESTAMPTZ      NOT NULL DEFAULT now(),

    -- PostGIS geometry
    geom            GEOGRAPHY(Point, 4326)
);

CREATE INDEX IF NOT EXISTS idx_stay_points_doituong
    ON stay_points (ma_doi_tuong, arrival);

-- PostGIS: GIST index cho stay_points (dung cho truy van cum lan can)
CREATE INDEX IF NOT EXISTS idx_stay_points_geom
    ON stay_points USING GIST (geom);

-- Trigger: tu dong cap nhat geom khi INSERT/UPDATE lat/lon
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

-- =====================================================================
-- 3) Dia diem thuong den (frequent locations)
-- =====================================================================
CREATE TABLE IF NOT EXISTS frequent_locations (
    id                   BIGSERIAL PRIMARY KEY,
    ma_doi_tuong         UUID            NOT NULL,
    cluster_id           INTEGER         NOT NULL,
    lat                  DOUBLE PRECISION NOT NULL,
    lon                  DOUBLE PRECISION NOT NULL,
    visit_count          INTEGER         NOT NULL,   -- so lan ghe
    total_dwell_minutes  BIGINT          NOT NULL,   -- tong thoi gian luu tru (phut)
    first_seen           TIMESTAMPTZ,
    last_seen            TIMESTAMPTZ,
    label                VARCHAR(255),               -- nhan (tu reverse geocoding)
    dominant_ma_cell     VARCHAR(64),
    dominant_tac         VARCHAR(64),
    average_stay_confidence DOUBLE PRECISION,
    signal_quality_score DOUBLE PRECISION,
    created_at           TIMESTAMPTZ     NOT NULL DEFAULT now(),

    -- PostGIS geometry
    geom                 GEOGRAPHY(Point, 4326),

    CONSTRAINT uq_freq_loc UNIQUE (ma_doi_tuong, cluster_id)
);

CREATE INDEX IF NOT EXISTS idx_freq_loc_doituong
    ON frequent_locations (ma_doi_tuong, visit_count DESC);

-- PostGIS: GIST index cho frequent_locations
CREATE INDEX IF NOT EXISTS idx_freq_loc_geom
    ON frequent_locations USING GIST (geom);

-- Trigger: tu dong cap nhat geom khi INSERT/UPDATE lat/lon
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
-- 4) View tien ich: tim dia diem thuong den trong ban kinh cu the
-- =====================================================================
-- Vi du su dung:
--   SELECT * FROM v_nearby_frequent_locations(21.028, 105.854, 500.0);
--   → Tra ve tat ca dia diem thuong den trong vong 500m quanh toa do (21.028, 105.854)
CREATE OR REPLACE VIEW v_nearby_frequent_locations_template AS
SELECT
    id,
    ma_doi_tuong,
    cluster_id,
    lat,
    lon,
    visit_count,
    total_dwell_minutes,
    label,
    -- ST_Distance tra ve khoang cach bang MET (vi dung GEOGRAPHY)
    ST_Distance(geom,
        ST_SetSRID(ST_MakePoint(105.854, 21.028), 4326)::geography
    ) AS distance_meters
FROM frequent_locations
WHERE
    ST_DWithin(
        geom,
        ST_SetSRID(ST_MakePoint(105.854, 21.028), 4326)::geography,
        500.0  -- ban kinh tinh bang met
    )
ORDER BY distance_meters ASC;

-- Ham co the su dung truc tiep (PostSQL >= 12):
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
-- 5) View tien ich: tim cac diem GPS tho trong ban kinh (cho debug)
-- =====================================================================
CREATE OR REPLACE FUNCTION find_nearby_gps_raw(
    p_lat        DOUBLE PRECISION,
    p_lon        DOUBLE PRECISION,
    p_radius_m   DOUBLE PRECISION DEFAULT 100.0,
    p_doi_tuong  UUID             DEFAULT NULL,
    p_from_time  TIMESTAMPTZ      DEFAULT NOW() - INTERVAL '7 days',
    p_to_time    TIMESTAMPTZ      DEFAULT NOW()
)
RETURNS TABLE (
    id              BIGINT,
    ma_doi_tuong    UUID,
    imei            VARCHAR,
    vi_do           DOUBLE PRECISION,
    kinh_do         DOUBLE PRECISION,
    thoi_gian       TIMESTAMPTZ,
    van_toc         DOUBLE PRECISION,
    distance_meters DOUBLE PRECISION
)
LANGUAGE SQL STABLE AS $$
    SELECT
        g.id,
        g.ma_doi_tuong,
        g.imei,
        g.vi_do,
        g.kinh_do,
        g.thoi_gian,
        g.van_toc,
        ST_Distance(g.geom,
            ST_SetSRID(ST_MakePoint(p_lon, p_lat), 4326)::geography
        ) AS distance_meters
    FROM gps_raw g
    WHERE
        ST_DWithin(
            g.geom,
            ST_SetSRID(ST_MakePoint(p_lon, p_lat), 4326)::geography,
            p_radius_m
        )
        AND g.thoi_gian BETWEEN p_from_time AND p_to_time
        AND (p_doi_tuong IS NULL OR g.ma_doi_tuong = p_doi_tuong)
    ORDER BY g.thoi_gian ASC;
$$;

-- =====================================================================
-- Ghi chu su dung PostGIS:
--   ST_DWithin(geom1, geom2, radius_m) → TRUE neu 2 diem trong ban kinh
--   ST_Distance(geom1, geom2) → khoang cach bang met (dung GEOGRAPHY)
--   ST_MakePoint(lon, lat) → luu y: thu tu la (kinh_do, vi_do)
-- =====================================================================

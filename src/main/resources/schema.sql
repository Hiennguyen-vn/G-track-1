-- =====================================================================
--  Schema PostgreSQL cho demo "Tim diem thuong den" tu du lieu GPS
--  (DU LIEU MO PHONG / AN DANH - dung cho hoc tap, kiem thu thuat toan)
-- =====================================================================
--  Goi y: neu can truy van khong gian nang cao (ban kinh, lan can...),
--  co the bat PostGIS. Phan PostGIS de o dang TUY CHON ben duoi.
-- =====================================================================

-- (Tuy chon) Bat PostGIS:
-- CREATE EXTENSION IF NOT EXISTS postgis;

-- ---------------------------------------------------------------------
-- 1) Du lieu GPS tho (raw)
-- ---------------------------------------------------------------------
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
    ma_doi_tuong         UUID
    -- (Tuy chon PostGIS) , geom GEOGRAPHY(Point, 4326)
);

-- Index phuc vu truy van theo doi tuong + thoi gian (rat hay dung).
CREATE INDEX IF NOT EXISTS idx_gps_raw_doituong_thoigian
    ON gps_raw (ma_doi_tuong, thoi_gian);

-- Tranh trung lap ban ghi (1 thiet bi, 1 moc thoi gian).
CREATE UNIQUE INDEX IF NOT EXISTS uq_gps_raw_imei_thoigian
    ON gps_raw (imei, thoi_gian);

-- (Tuy chon PostGIS) Index khong gian:
-- CREATE INDEX IF NOT EXISTS idx_gps_raw_geom ON gps_raw USING GIST (geom);

-- ---------------------------------------------------------------------
-- 2) Diem dung (stay points) - ket qua buoc phat hien diem dung
-- ---------------------------------------------------------------------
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
    created_at      TIMESTAMPTZ      NOT NULL DEFAULT now()
    -- (Tuy chon PostGIS) , geom GEOGRAPHY(Point, 4326)
);

CREATE INDEX IF NOT EXISTS idx_stay_points_doituong
    ON stay_points (ma_doi_tuong, arrival);

-- ---------------------------------------------------------------------
-- 3) Dia diem thuong den (frequent locations) - ket qua gom cum
-- ---------------------------------------------------------------------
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
    label                VARCHAR(255),               -- nhan tuy chon (vi du tu reverse geocoding)
    dominant_ma_cell     VARCHAR(64),
    dominant_tac         VARCHAR(64),
    average_stay_confidence DOUBLE PRECISION,
    signal_quality_score DOUBLE PRECISION,
    created_at           TIMESTAMPTZ     NOT NULL DEFAULT now(),
    CONSTRAINT uq_freq_loc UNIQUE (ma_doi_tuong, cluster_id)
    -- (Tuy chon PostGIS) , geom GEOGRAPHY(Point, 4326)
);

CREATE INDEX IF NOT EXISTS idx_freq_loc_doituong
    ON frequent_locations (ma_doi_tuong, visit_count DESC);

-- ---------------------------------------------------------------------
-- Goi y nap geom tu lat/lon (khi dung PostGIS):
--   UPDATE gps_raw SET geom = ST_SetSRID(ST_MakePoint(kinh_do, vi_do), 4326);
-- ---------------------------------------------------------------------

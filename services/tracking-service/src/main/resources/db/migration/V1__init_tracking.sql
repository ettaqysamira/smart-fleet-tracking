-- Étape 5 : tracking-service (base partagée, schéma dédié).
-- Extension PostGIS requise pour les index GiST et les fonctions géométriques.
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE SCHEMA IF NOT EXISTS tracking;

CREATE TABLE IF NOT EXISTS tracking.positions (
    id                  BIGSERIAL PRIMARY KEY,
    device_id           VARCHAR(100) NOT NULL,
    company_id          BIGINT NOT NULL,
    lat                 DOUBLE PRECISION NOT NULL,
    lon                 DOUBLE PRECISION NOT NULL,
    geom                geometry(Point, 4326),
    speed_kmh           DOUBLE PRECISION NOT NULL,
    heading             DOUBLE PRECISION,
    recorded_at         TIMESTAMPTZ NOT NULL,
    source              VARCHAR(50) NOT NULL DEFAULT 'gps',
    simulated           BOOLEAN NOT NULL DEFAULT FALSE,
    status              VARCHAR(20) NOT NULL DEFAULT 'VALID',
    quarantine_reason   VARCHAR(200),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_positions_device_recorded
    ON tracking.positions (device_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_positions_company_recorded
    ON tracking.positions (company_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_positions_geom
    ON tracking.positions USING GIST (geom);
CREATE INDEX IF NOT EXISTS idx_positions_status
    ON tracking.positions (status);

CREATE TABLE IF NOT EXISTS tracking.trips (
    id           BIGSERIAL PRIMARY KEY,
    company_id   BIGINT NOT NULL,
    device_id    VARCHAR(100) NOT NULL,
    start_at     TIMESTAMPTZ NOT NULL,
    end_at       TIMESTAMPTZ NOT NULL,
    distance_m   DOUBLE PRECISION NOT NULL DEFAULT 0,
    duration_s   BIGINT NOT NULL DEFAULT 0,
    avg_speed_kmh DOUBLE PRECISION NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_trips_device_start ON tracking.trips (device_id, start_at DESC);

CREATE TABLE IF NOT EXISTS tracking.stops (
    id            BIGSERIAL PRIMARY KEY,
    trip_id       BIGINT REFERENCES tracking.trips (id),
    company_id    BIGINT NOT NULL,
    device_id     VARCHAR(100) NOT NULL,
    start_at      TIMESTAMPTZ NOT NULL,
    end_at        TIMESTAMPTZ NOT NULL,
    duration_s    BIGINT NOT NULL DEFAULT 0,
    lat           DOUBLE PRECISION,
    lon           DOUBLE PRECISION,
    radius_m      INTEGER NOT NULL DEFAULT 60
);

CREATE INDEX IF NOT EXISTS idx_stops_device ON tracking.stops (device_id, start_at DESC);

CREATE TABLE IF NOT EXISTS tracking.zones (
    id             BIGSERIAL PRIMARY KEY,
    company_id     BIGINT NOT NULL,
    name           VARCHAR(200) NOT NULL,
    type           VARCHAR(20) NOT NULL CHECK (type IN ('CIRCLE', 'POLYGON')),
    center_lat     DOUBLE PRECISION,
    center_lon     DOUBLE PRECISION,
    radius_m       INTEGER,
    polygon_wkt    TEXT,
    min_dwell_min  INTEGER NOT NULL DEFAULT 10,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_zones_company ON tracking.zones (company_id);

CREATE TABLE IF NOT EXISTS tracking.zone_events (
    id           BIGSERIAL PRIMARY KEY,
    zone_id      BIGINT REFERENCES tracking.zones (id),
    company_id   BIGINT NOT NULL,
    device_id    VARCHAR(100) NOT NULL,
    type         VARCHAR(20) NOT NULL CHECK (type IN ('ENTRY', 'EXIT')),
    occurred_at  TIMESTAMPTZ NOT NULL,
    position_id  BIGINT REFERENCES tracking.positions (id)
);

CREATE INDEX IF NOT EXISTS idx_zone_events_device ON tracking.zone_events (device_id, occurred_at DESC);

CREATE TABLE IF NOT EXISTS tracking.alerts (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL,
    device_id        VARCHAR(100) NOT NULL,
    type             VARCHAR(30) NOT NULL,
    severity         VARCHAR(10) NOT NULL,
    message          TEXT NOT NULL,
    triggered_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    acknowledged     BOOLEAN NOT NULL DEFAULT FALSE,
    acknowledged_at  TIMESTAMPTZ,
    position_id      BIGINT REFERENCES tracking.positions (id),
    zone_id          BIGINT REFERENCES tracking.zones (id)
);

CREATE INDEX IF NOT EXISTS idx_alerts_company_ack ON tracking.alerts (company_id, acknowledged, triggered_at DESC);
CREATE INDEX IF NOT EXISTS idx_alerts_device ON tracking.alerts (device_id, triggered_at DESC);
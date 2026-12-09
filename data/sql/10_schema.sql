-- Schema de donnees geographiques (OpenStreetMap, ODbL).
-- Table gis.schools / gis.restrictions : charges depuis le PBF (03/04).
-- Table gis.restrictions_manual : restrictions verifiees manuellement (source='manuel').
CREATE SCHEMA IF NOT EXISTS gis;

CREATE TABLE IF NOT EXISTS gis.schools (
    id           BIGSERIAL PRIMARY KEY,
    osm_id       TEXT,
    osm_type     TEXT,
    name         TEXT,
    category     TEXT,
    sensitive_zone BOOLEAN,
    geom         geometry(Geometry, 4326),
    extracted_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS gis.restrictions (
    id           BIGSERIAL PRIMARY KEY,
    osm_id       TEXT,
    osm_type     TEXT,
    highway      TEXT,
    maxheight    TEXT,
    maxweight    TEXT,
    maxwidth     TEXT,
    hgv          TEXT,
    tags         JSONB,
    geom         geometry(Geometry, 4326),
    source       TEXT DEFAULT 'osm',
    extracted_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS gis.restrictions_manual (
    id           BIGSERIAL PRIMARY KEY,
    name         TEXT,
    kind         TEXT,
    value        TEXT,
    geom         geometry(Geometry, 4326),
    source       TEXT DEFAULT 'manuel',
    verified_by  TEXT,
    verified_at  DATE,
    notes        TEXT
);

CREATE TABLE IF NOT EXISTS gis.stg (
    json TEXT
);

CREATE INDEX IF NOT EXISTS idx_schools_geom ON gis.schools USING GIST (geom);
CREATE INDEX IF NOT EXISTS idx_restrictions_geom ON gis.restrictions USING GIST (geom);
CREATE INDEX IF NOT EXISTS idx_restrictions_hgv ON gis.restrictions (hgv);
CREATE INDEX IF NOT EXISTS idx_restrictions_manual_geom ON gis.restrictions_manual USING GIST (geom);

ANALYZE gis.schools;
ANALYZE gis.restrictions;
ANALYZE gis.restrictions_manual;
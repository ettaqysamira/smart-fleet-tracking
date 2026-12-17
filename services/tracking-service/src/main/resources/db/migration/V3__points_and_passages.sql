-- Référentiel de points géographiques réutilisables et passages sur les trajets.
-- Aligne le schéma tracking sur la modélisation :
--   Trajet (id, duree, distance, #PtDep, #PtArr)
--   Point  (id, name, lat, lon, radius_m, geom)
--   Passage (trip_id, point_id, passed_at) — classe d'association * — *

CREATE TABLE IF NOT EXISTS tracking.points (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL,
    name        VARCHAR(120) NOT NULL,
    lat         DOUBLE PRECISION NOT NULL,
    lon         DOUBLE PRECISION NOT NULL,
    radius_m    INTEGER NOT NULL DEFAULT 150,
    geom        geometry(Point, 4326),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_points_company_name UNIQUE (company_id, name)
);

CREATE INDEX IF NOT EXISTS idx_points_company ON tracking.points (company_id);
CREATE INDEX IF NOT EXISTS idx_points_geom ON tracking.points USING GIST (geom);

ALTER TABLE tracking.trips
    ADD COLUMN IF NOT EXISTS departure_point_id BIGINT REFERENCES tracking.points (id),
    ADD COLUMN IF NOT EXISTS arrival_point_id BIGINT REFERENCES tracking.points (id);

CREATE INDEX IF NOT EXISTS idx_trips_departure_point ON tracking.trips (departure_point_id);
CREATE INDEX IF NOT EXISTS idx_trips_arrival_point ON tracking.trips (arrival_point_id);

CREATE TABLE IF NOT EXISTS tracking.passages (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL,
    trip_id     BIGINT NOT NULL REFERENCES tracking.trips (id) ON DELETE CASCADE,
    point_id    BIGINT NOT NULL REFERENCES tracking.points (id) ON DELETE CASCADE,
    passed_at   TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_passages_trip_time ON tracking.passages (trip_id, passed_at ASC);
CREATE INDEX IF NOT EXISTS idx_passages_point_time ON tracking.passages (point_id, passed_at DESC);

-- Points de référence Casablanca (entreprise 1) alignés sur le simulateur.
INSERT INTO tracking.points (company_id, name, lat, lon, radius_m, geom)
VALUES
    (1, 'Derb Omar', 33.5880, -7.6120, 200, ST_SetSRID(ST_MakePoint(-7.6120, 33.5880), 4326)),
    (1, 'EMSI Roudani', 33.5777, -7.6372, 200, ST_SetSRID(ST_MakePoint(-7.6372, 33.5777), 4326)),
    (1, 'Port de Casablanca', 33.6047, -7.6239, 250, ST_SetSRID(ST_MakePoint(-7.6239, 33.6047), 4326)),
    (1, 'Ain Sebaâ', 33.6040, -7.5400, 250, ST_SetSRID(ST_MakePoint(-7.5400, 33.6040), 4326)),
    (1, 'Maârif', 33.5900, -7.6250, 200, ST_SetSRID(ST_MakePoint(-7.6250, 33.5900), 4326))
ON CONFLICT (company_id, name) DO NOTHING;

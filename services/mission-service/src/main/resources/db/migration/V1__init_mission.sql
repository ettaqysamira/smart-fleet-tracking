-- mission-service : schéma « mission » (étapes 7).
-- Données de référence : clients, expéditions, missions, arrêts, historique,
-- audit et preuves de livraison. Isolation stricte par company_id.

CREATE SCHEMA IF NOT EXISTS mission;

CREATE TABLE IF NOT EXISTS mission.clients (
    id           BIGSERIAL PRIMARY KEY,
    company_id   BIGINT NOT NULL,
    name         VARCHAR(120) NOT NULL,
    email        VARCHAR(255),
    phone        VARCHAR(30),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_clients_company ON mission.clients (company_id);

CREATE TABLE IF NOT EXISTS mission.shipments (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL,
    reference        VARCHAR(40) NOT NULL,
    client_id        BIGINT,
    origin_name      VARCHAR(120) NOT NULL,
    origin_lat       DOUBLE PRECISION,
    origin_lon       DOUBLE PRECISION,
    dest_name        VARCHAR(120) NOT NULL,
    dest_lat         DOUBLE PRECISION,
    dest_lon         DOUBLE PRECISION,
    cargo_description VARCHAR(255),
    cargo_weight_kg  INTEGER,
    pickup_at        TIMESTAMPTZ,
    delivery_at      TIMESTAMPTZ,
    status           VARCHAR(20) NOT NULL DEFAULT 'BROUILLON',
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_shipments_company_reference UNIQUE (company_id, reference)
);

CREATE INDEX IF NOT EXISTS idx_shipments_company ON mission.shipments (company_id);
CREATE INDEX IF NOT EXISTS idx_shipments_status ON mission.shipments (status);

CREATE TABLE IF NOT EXISTS mission.missions (
    id                 BIGSERIAL PRIMARY KEY,
    company_id         BIGINT NOT NULL,
    reference          VARCHAR(40) NOT NULL,
    shipment_id        BIGINT,
    driver_id          BIGINT NOT NULL,
    vehicle_id         BIGINT NOT NULL,
    status             VARCHAR(20) NOT NULL DEFAULT 'BROUILLON',
    origin_name        VARCHAR(120),
    origin_lat         DOUBLE PRECISION,
    origin_lon         DOUBLE PRECISION,
    dest_name          VARCHAR(120),
    dest_lat           DOUBLE PRECISION,
    dest_lon           DOUBLE PRECISION,
    cargo_description  VARCHAR(255),
    cargo_weight_kg    INTEGER,
    route_id           VARCHAR(40),
    route_distance_km  DOUBLE PRECISION,
    route_duration_min DOUBLE PRECISION,
    route_justification VARCHAR(1000),
    started_at         TIMESTAMPTZ,
    completed_at       TIMESTAMPTZ,
    proof_url          VARCHAR(500),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by         VARCHAR(120),
    CONSTRAINT uq_missions_company_reference UNIQUE (company_id, reference)
);

CREATE INDEX IF NOT EXISTS idx_missions_company ON mission.missions (company_id);
CREATE INDEX IF NOT EXISTS idx_missions_driver ON mission.missions (driver_id);
CREATE INDEX IF NOT EXISTS idx_missions_vehicle ON mission.missions (vehicle_id);
CREATE INDEX IF NOT EXISTS idx_missions_status ON mission.missions (status);

CREATE TABLE IF NOT EXISTS mission.mission_stops (
    id             BIGSERIAL PRIMARY KEY,
    mission_id     BIGINT NOT NULL REFERENCES mission.missions (id),
    seq            INTEGER NOT NULL,
    type           VARCHAR(20) NOT NULL,        -- CHARGEUR / LIVRAISON
    location_name  VARCHAR(120) NOT NULL,
    lat            DOUBLE PRECISION,
    lon            DOUBLE PRECISION,
    planned_at     TIMESTAMPTZ,
    actual_at      TIMESTAMPTZ,
    status         VARCHAR(20) NOT NULL DEFAULT 'PLANIFIÉ',
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_mission_stops_mission ON mission.mission_stops (mission_id);

CREATE TABLE IF NOT EXISTS mission.mission_status_history (
    id          BIGSERIAL PRIMARY KEY,
    mission_id  BIGINT NOT NULL REFERENCES mission.missions (id),
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    changed_by  VARCHAR(120),
    reason      VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_mission_status_history_mission
    ON mission.mission_status_history (mission_id);

CREATE TABLE IF NOT EXISTS mission.mission_audit (
    id           BIGSERIAL PRIMARY KEY,
    mission_id   BIGINT NOT NULL REFERENCES mission.missions (id),
    action       VARCHAR(30) NOT NULL,          -- CREATED / ASSIGNED / ... / UPDATED
    field_name   VARCHAR(100),
    old_value    VARCHAR(1000),
    new_value    VARCHAR(1000),
    changed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    changed_by   VARCHAR(120),
    source       VARCHAR(20) NOT NULL DEFAULT 'manuel'  -- manuel / api
);

CREATE INDEX IF NOT EXISTS idx_mission_audit_mission ON mission.mission_audit (mission_id);

CREATE TABLE IF NOT EXISTS mission.proofs_of_delivery (
    id            BIGSERIAL PRIMARY KEY,
    mission_id    BIGINT NOT NULL REFERENCES mission.missions (id),
    signature_name VARCHAR(120),
    signature_data VARCHAR(4000),
    photo_url     VARCHAR(500),
    signed_at     TIMESTAMPTZ,
    delivered_at  TIMESTAMPTZ,
    lat           DOUBLE PRECISION,
    lon           DOUBLE PRECISION,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_proofs_mission ON mission.proofs_of_delivery (mission_id);

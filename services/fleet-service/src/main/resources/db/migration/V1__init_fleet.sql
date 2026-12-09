-- fleet-service : schéma et tables.
CREATE SCHEMA IF NOT EXISTS fleet;

CREATE TABLE IF NOT EXISTS fleet.vehicle_profiles (
    id              BIGSERIAL PRIMARY KEY,
    company_id      BIGINT NOT NULL,
    name            VARCHAR(120) NOT NULL,
    max_weight_kg   INTEGER NOT NULL,
    height_cm       INTEGER NOT NULL,
    width_cm        INTEGER NOT NULL,
    length_cm       INTEGER NOT NULL,
    payload_kg      INTEGER NOT NULL,
    consumption_l_per_100km NUMERIC(5,1) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_vehicle_profiles_company_name UNIQUE (company_id, name)
);

CREATE TABLE IF NOT EXISTS fleet.vehicles (
    id            BIGSERIAL PRIMARY KEY,
    company_id    BIGINT NOT NULL,
    registration  VARCHAR(20) NOT NULL,
    brand         VARCHAR(80),
    model         VARCHAR(80),
    year          INTEGER,
    status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    profile_id    BIGINT REFERENCES fleet.vehicle_profiles (id),
    device_id     BIGINT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_vehicles_company_registration UNIQUE (company_id, registration)
);

CREATE INDEX IF NOT EXISTS idx_vehicles_company_status ON fleet.vehicles (company_id, status);
CREATE INDEX IF NOT EXISTS idx_vehicles_profile ON fleet.vehicles (profile_id);

CREATE TABLE IF NOT EXISTS fleet.drivers (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL,
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    email       VARCHAR(255),
    phone       VARCHAR(30),
    hire_date   DATE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_drivers_company ON fleet.drivers (company_id);

CREATE TABLE IF NOT EXISTS fleet.driver_licenses (
    id          BIGSERIAL PRIMARY KEY,
    driver_id   BIGINT NOT NULL REFERENCES fleet.drivers (id),
    category    VARCHAR(10) NOT NULL,
    number      VARCHAR(40) NOT NULL,
    issued_at   DATE,
    expires_at  DATE,
    CONSTRAINT uq_driver_licenses_number UNIQUE (number)
);

CREATE TABLE IF NOT EXISTS fleet.assignments (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL,
    driver_id   BIGINT NOT NULL REFERENCES fleet.drivers (id),
    vehicle_id  BIGINT NOT NULL REFERENCES fleet.vehicles (id),
    start_at    TIMESTAMPTZ NOT NULL,
    end_at      TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_assignments_company ON fleet.assignments (company_id);
CREATE INDEX IF NOT EXISTS idx_assignments_driver ON fleet.assignments (driver_id);
CREATE INDEX IF NOT EXISTS idx_assignments_vehicle ON fleet.assignments (vehicle_id);

CREATE TABLE IF NOT EXISTS fleet.devices (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL,
    label       VARCHAR(120) NOT NULL,
    kind        VARCHAR(20) NOT NULL,
    serial      VARCHAR(80),
    vehicle_id  BIGINT REFERENCES fleet.vehicles (id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_devices_company_serial UNIQUE (company_id, serial)
);
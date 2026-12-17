-- Relation explicite entre une position GPS valide et le trajet segmenté.
-- Les positions historiques restent nullable afin de permettre une migration
-- sans réécrire les données déjà présentes.
ALTER TABLE tracking.trips
    ALTER COLUMN end_at DROP NOT NULL;

ALTER TABLE tracking.stops
    ALTER COLUMN end_at DROP NOT NULL;

ALTER TABLE tracking.positions
    ADD COLUMN IF NOT EXISTS trip_id BIGINT REFERENCES tracking.trips (id);

CREATE INDEX IF NOT EXISTS idx_positions_trip_time
    ON tracking.positions (trip_id, recorded_at ASC);

CREATE INDEX IF NOT EXISTS idx_positions_company_device_time
    ON tracking.positions (company_id, device_id, recorded_at DESC);

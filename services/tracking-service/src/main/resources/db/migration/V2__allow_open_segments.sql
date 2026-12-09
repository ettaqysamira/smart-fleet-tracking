-- Les trajets et arrêts ouverts n'ont pas encore de date de fin.
ALTER TABLE tracking.trips ALTER COLUMN end_at DROP NOT NULL;
ALTER TABLE tracking.stops ALTER COLUMN end_at DROP NOT NULL;

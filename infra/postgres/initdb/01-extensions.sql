-- Initialisation de la base PostGIS partagée (Étape 1).
-- Chaque service disposera de son propre schéma ou base à l'étape suivante.
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS postgis_topology;
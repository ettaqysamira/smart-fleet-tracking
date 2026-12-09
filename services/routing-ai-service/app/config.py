"""Configuration du service par variables d'environnement (aucun secret en dur)."""

from __future__ import annotations

import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    # Valhalla local (container) — moteur de routage camion.
    valhalla_url: str = os.getenv("VALHALLA_ROUTE_URL", "http://valhalla:8002/route")
    valhalla_timeout_s: float = float(os.getenv("VALHALLA_TIMEOUT_S", "10"))

    # PostGIS — référentiel partagé (écoles, restrictions), schéma gis.
    postgres_host: str = os.getenv("POSTGRES_HOST", "localhost")
    postgres_port: int = int(os.getenv("POSTGRES_PORT", "5432"))
    postgres_db: str = os.getenv("POSTGRES_DB", "smartfleet")
    postgres_user: str = os.getenv("POSTGRES_USER", "smartfleet")
    postgres_password: str = os.getenv("POSTGRES_PASSWORD", "smartfleet_dev_password_a_changer")

    # Écoles : rayon de vigilance autour du tracé (mètres).
    school_radius_m: int = int(os.getenv("ROUTING_SCHOOL_RADIUS_M", "300"))

    # Carburant : prix par litre (MAD), configurable.
    fuel_price_mad_per_l: float = float(os.getenv("ROUTING_FUEL_PRICE_MAD_L", "13.5"))

    # Poids par défaut du score J(r) = wt·T + wc·C + ws·S + we·E.
    weight_time: float = float(os.getenv("ROUTING_WEIGHT_TIME", "0.40"))
    weight_cost: float = float(os.getenv("ROUTING_WEIGHT_COST", "0.30"))
    weight_risk: float = float(os.getenv("ROUTING_WEIGHT_RISK", "0.15"))
    weight_school: float = float(os.getenv("ROUTING_WEIGHT_SCHOOL", "0.15"))

    # Détection : seuil de déviation (mètres) et paramètres DBSCAN/Isolation Forest.
    deviation_threshold_m: float = float(os.getenv("ROUTING_DEVIATION_THRESHOLD_M", "500"))
    dbscan_eps_m: float = float(os.getenv("ROUTING_DBSCAN_EPS_M", "80"))
    dbscan_min_samples: int = int(os.getenv("ROUTING_DBSCAN_MIN_SAMPLES", "3"))
    isolation_contamination: float = float(os.getenv("ROUTING_IF_CONTAMINATION", "0.05"))


settings = Settings()
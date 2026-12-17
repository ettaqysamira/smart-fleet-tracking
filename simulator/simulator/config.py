"""Configuration du simulateur par variables d'environnement (jamais de secret en dur)."""

from __future__ import annotations

import os
from dataclasses import dataclass


@dataclass
class SimConfig:
    vehicles: int = int(os.getenv("SIM_VEHICLES", "12"))
    frequency_sec: int = int(os.getenv("SIM_FREQUENCY_SEC", "2"))
    base_speed_kmh: float = float(os.getenv("SIM_BASE_SPEED_KMH", "40"))
    anomaly_speeding_pct: float = float(os.getenv("SIM_ANOMALY_SPEEDING_PCT", "5"))
    anomaly_stop_pct: float = float(os.getenv("SIM_ANOMALY_STOP_PCT", "5"))
    anomaly_deviation_pct: float = float(os.getenv("SIM_ANOMALY_DEVIATION_PCT", "3"))
    anomaly_signal_loss_pct: float = float(os.getenv("SIM_ANOMALY_SIGNAL_LOSS_PCT", "2"))
    history_weeks: int = int(os.getenv("SIM_HISTORY_WEEKS", "4"))
    fleet_file: str = os.getenv("SIM_FLEET_FILE", "data/config/fleet-demo.json")
    valhalla_url: str = os.getenv("VALHALLA_URL", "http://valhalla:8002/route")
    tracking_url: str = os.getenv("TRACKING_URL", "http://api-gateway:8080/api/v1/tracking/positions")
    auth_url: str = os.getenv("AUTH_URL", "http://api-gateway:8080/api/v1/auth/login")
    auth_email: str = os.getenv("AUTH_EMAIL", "admin@acme.ma")
    auth_password: str = os.getenv("AUTH_PASSWORD", "password")
    seed: int = int(os.getenv("SIM_SEED", "42"))


def from_env() -> SimConfig:
    return SimConfig()

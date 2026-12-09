"""Injection déterministe d'anomalies (graine configurable pour la répétabilité)."""

from __future__ import annotations

import math
import random
from dataclasses import dataclass


@dataclass
class AnomalyRates:
    speeding_pct: float = 5.0   # % de véhicules avec excès de vitesse sur une plage
    stop_pct: float = 5.0       # % de véhicules avec arrêt prolongé
    deviation_pct: float = 3.0  # % de véhicules avec déviation de trajet
    signal_loss_pct: float = 2.0  # % de véhicules avec perte de signal


def _roll(rng: random.Random, pct: float) -> bool:
    return rng.random() * 100.0 < pct


def inject_speeding(speeds: list[float], start: int, length: int, factor: float = 1.6) -> None:
    """Excès de vitesse sur une plage de positions."""
    for i in range(start, min(start + length, len(speeds))):
        speeds[i] = speeds[i] * factor


def inject_stop(positions: list[dict], start: int, duration_minutes: int, interval_sec: int) -> None:
    """Arrêt : répète la dernière position valide (zéro mouvement sur la durée)."""
    if start >= len(positions):
        return
    anchor = dict(positions[start - 1]) if start > 0 else dict(positions[0])
    count = max(1, duration_minutes * 60 // max(1, interval_sec))
    for i in range(start, min(start + count, len(positions))):
        positions[i] = dict(anchor)
        positions[i]["speedKmh"] = 0.0


def inject_deviation(points: list[tuple[float, float]], idx: int, offset_m: float = 400.0) -> list[tuple[float, float]]:
    """Décale un point de la route d'un offset latéral (mètres) pour simuler une déviation."""
    if not points or idx < 0 or idx >= len(points):
        return points
    lat, lon = points[idx]
    d_lat = offset_m / 111_000.0
    d_lon = offset_m / (111_000.0 * math.cos(math.radians(lat)))
    deviated = list(points)
    deviated[idx] = (lat + d_lat, lon + d_lon)
    return deviated


def choose_anomalies(rng: random.Random, rates: AnomalyRates) -> dict[str, bool]:
    return {
        "speeding": _roll(rng, rates.speeding_pct),
        "stop": _roll(rng, rates.stop_pct),
        "deviation": _roll(rng, rates.deviation_pct),
        "signal_loss": _roll(rng, rates.signal_loss_pct),
    }
"""Profil horaire de trafic simulé et bruit de vitesse."""

from __future__ import annotations

import random

from .labels import traffic_factor


def speed_for_hour(base_speed_kmh: float, hour: int, rng: random.Random) -> float:
    """Vitesse instantanée simulée = vitesse de base × facteur horaire × bruit ±10 %."""
    factor = traffic_factor(hour)
    noise = 0.9 + 0.2 * rng.random()
    return max(5.0, base_speed_kmh * factor * noise)
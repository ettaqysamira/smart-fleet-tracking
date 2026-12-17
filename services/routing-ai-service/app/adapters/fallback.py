"""Adaptateur de repli — routes simulées, systématiquement étiquetées « simulé »."""

from __future__ import annotations

import math

from ..schemas import PointLatLon, TruckProfile
from .base import RawRoute


def haversine_km(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    R = 6371.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * R * math.atan2(math.sqrt(a), math.sqrt(1 - a))


class FallbackAdapter:
    """Repli quand Valhalla est indisponible : deux routes droites simulées."""

    name = "fallback_simule"

    def route(
        self,
        origin: PointLatLon,
        destination: PointLatLon,
        truck: TruckProfile,
        stops: list[PointLatLon] | None = None,
    ) -> list[RawRoute]:
        direct_km = haversine_km(origin.lat, origin.lon, destination.lat, destination.lon)
        speed_kmh = 40.0  # vitesse moyenne camion simulée
        return [
            RawRoute(
                route_id="A",
                name="Ligne droite (simulée)",
                distance_km=round(direct_km, 3),
                duration_min=round(direct_km / speed_kmh * 60.0, 1),
                polyline=None,
                points=[(origin.lat, origin.lon), (destination.lat, destination.lon)],
                source="fallback_simule",
                simulated=True,
            ),
            RawRoute(
                route_id="B",
                name="Variante avec détour (simulée)",
                distance_km=round(direct_km * 1.25, 3),
                duration_min=round(direct_km * 1.25 / speed_kmh * 60.0 * 1.15, 1),
                polyline=None,
                points=[(origin.lat, origin.lon), (destination.lat, destination.lon)],
                source="fallback_simule",
                simulated=True,
            ),
        ]

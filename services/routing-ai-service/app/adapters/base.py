"""Interface remplaçable d'adaptateur de routage camion."""

from __future__ import annotations

from dataclasses import dataclass, field
from typing import Protocol

from ..schemas import PointLatLon, TruckProfile


@dataclass
class RawRoute:
    """Route brute renvoyée par un adaptateur (avant enrichissement)."""

    route_id: str
    name: str
    distance_km: float
    duration_min: float
    polyline: str | None = None
    geometry_geojson: dict | None = None
    points: list[tuple[float, float]] = field(default_factory=list)  # (lat, lon)
    source: str = "unknown"
    simulated: bool = False


class RoutingAdapter(Protocol):
    """Contrat d'adaptateur de routage : remplaçable (Valhalla, OSRM, simulé...)."""

    name: str

    def route(
        self,
        origin: PointLatLon,
        destination: PointLatLon,
        truck: TruckProfile,
        stops: list[PointLatLon] | None = None,
    ) -> list[RawRoute]:
        """Retourne au moins une route ; peut échouer (l'appelant gère le fallback)."""
        ...

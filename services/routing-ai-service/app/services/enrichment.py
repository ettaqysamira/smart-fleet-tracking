"""Enrichissement des routes : écoles, trafic simulé par profil horaire, coût carburant."""

from __future__ import annotations

from ..config import settings
from ..schemas import (
    RouteCandidate,
    SchoolNearby,
    TrafficProfile,
    TruckProfile,
)
from ..adapters.base import RawRoute
from .geo import GeoRepository

# Profil horaire de trafic simulé (facteur de vitesse : 1.0 = fluide).
_TRAFFIC_PROFILE = {
    0: 1.00, 1: 1.00, 2: 1.00, 3: 1.00, 4: 1.00, 5: 1.00,
    6: 0.65, 7: 0.55, 8: 0.50, 9: 0.60,
    10: 0.80, 11: 0.80, 12: 0.75, 13: 0.75, 14: 0.80, 15: 0.80, 16: 0.85,
    17: 0.55, 18: 0.50, 19: 0.60, 20: 0.75,
    21: 0.90, 22: 0.95, 23: 0.95,
}


def traffic_factor(hour: int) -> float:
    return _TRAFFIC_PROFILE.get(hour, 0.90)


def fuel_cost_mad(
    distance_km: float,
    consumption_l_per_100km: float,
    price_mad_per_l: float,
) -> float:
    """Coût carburant = consommation × distance × prix (configurable)."""
    return round(consumption_l_per_100km / 100.0 * distance_km * price_mad_per_l, 2)


def school_risk_level(schools: list[SchoolNearby]) -> str:
    """Niveau de vigilance écoles : facteur de vigilance, jamais une interdiction."""
    if not schools:
        return "faible"
    nearest = min(s.distance_m for s in schools)
    if nearest <= 100:
        return "elevee"
    if nearest <= 200:
        return "moyenne"
    return "faible"


def enrich_route(
    raw: RawRoute,
    geo: GeoRepository,
    truck: TruckProfile,
    hour: int,
    fuel_price_mad_per_l: float,
    consumption_l_per_100km: float,
    school_radius_m: int,
) -> RouteCandidate:
    """Enrichit une route brute (écoles, trafic, coût) — sans score (ajouté ensuite)."""
    schools, _ = geo.schools_nearby(raw.points, school_radius_m)
    flags, unknown = geo.restrictions_on_route(raw.points, truck)
    compatible = not any(f.blocked for f in flags)
    cost = fuel_cost_mad(raw.distance_km, consumption_l_per_100km, fuel_price_mad_per_l)
    return RouteCandidate(
        route_id=raw.route_id,
        name=raw.name,
        geometry_polyline=raw.polyline,
        geometry_geojson=raw.geometry_geojson,
        distance_km=round(raw.distance_km, 3),
        duration_min=round(raw.duration_min, 1),
        fuel_cost_mad=cost,
        schools_nearby=schools,
        school_count=len(schools),
        school_risk=school_risk_level(schools),
        traffic=TrafficProfile(hour=hour, factor=traffic_factor(hour), source="simulation-horaire"),
        compatible=compatible,
        restriction_flags=flags,
        unknown_restrictions=unknown,
        score=None,  # type: ignore[arg-type]  # rempli par scoring.score_routes
        justification=[],
    )

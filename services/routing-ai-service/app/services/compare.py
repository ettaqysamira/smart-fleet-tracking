"""Orchestration de la comparaison de routes : adaptateur → enrich → score → méta."""

from __future__ import annotations

from datetime import datetime, timezone

from ..adapters import FallbackAdapter, RoutingAdapter, ValhallaAdapter
from ..config import settings
from ..schemas import (
    Meta,
    RouteCandidate,
    RouteCompareRequest,
    RouteCompareResponse,
    WeightsConfig,
)
from .enrichment import enrich_route
from .geo import GeoRepository
from .scoring import score_routes


def _default_adapter() -> RoutingAdapter:
    return ValhallaAdapter()


def compare_routes(
    request: RouteCompareRequest,
    adapter: RoutingAdapter | None = None,
    geo: GeoRepository | None = None,
) -> RouteCompareResponse:
    """Compare au moins deux routes et renvoie la meilleure avec justification."""
    geo = geo or GeoRepository()
    weights: WeightsConfig = request.weights or WeightsConfig(
        wt=settings.weight_time, wc=settings.weight_cost,
        ws=settings.weight_risk, we=settings.weight_school,
    )
    fuel_price = request.fuel_price_mad_per_l \
        if request.fuel_price_mad_per_l is not None else settings.fuel_price_mad_per_l
    hour = request.departure_hour if request.departure_hour is not None \
        else datetime.now(timezone.utc).hour

    raw_routes = None
    adapter_used: RoutingAdapter = adapter or _default_adapter()
    if adapter is None:
        try:
            raw_routes = adapter_used.route(request.origin, request.destination, request.truck)
        except Exception:
            raw_routes = None
            adapter_used = FallbackAdapter()
            raw_routes = adapter_used.route(request.origin, request.destination, request.truck)
    else:
        raw_routes = adapter_used.route(request.origin, request.destination, request.truck)

    if not raw_routes:
        adapter_used = FallbackAdapter()
        raw_routes = adapter_used.route(request.origin, request.destination, request.truck)

    # Au moins deux routes comparées : si l'adaptateur n'en fournit qu'une, compléter.
    if len(raw_routes) == 1:
        extra = FallbackAdapter().route(request.origin, request.destination, request.truck)
        raw_routes = raw_routes + [r for r in extra if r.route_id not in {x.route_id for x in raw_routes}][:1]

    routes: list[RouteCandidate] = [
        enrich_route(
            raw, geo, request.truck, hour, fuel_price,
            consumption_l_per_100km=35.0,  # consommation camion par défaut (L/100 km)
            school_radius_m=settings.school_radius_m,
        )
        for raw in raw_routes
    ]
    score_routes(routes, weights)

    compatible = [r for r in routes if r.compatible]
    pool = compatible if compatible else routes
    recommended = min(pool, key=lambda r: r.score.J).route_id

    simulated = any(raw.simulated for raw in raw_routes)
    meta = Meta(
        source=adapter_used.name,
        generated_at=datetime.now(timezone.utc),
        simulated=simulated,
    )
    pricing = {
        "fuel_price_mad_per_l": fuel_price,
        "source": "config" if request.fuel_price_mad_per_l is not None else "config-defaut",
        "consumption_l_per_100km": 35.0,
    }
    return RouteCompareResponse(
        routes=routes,
        recommended_route_id=recommended,
        weights=weights,
        pricing=pricing,
        meta=meta,
    )
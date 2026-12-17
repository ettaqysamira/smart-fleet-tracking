"""routing-ai-service — API FastAPI (routage camion, scoring, VRP, détection)."""

from __future__ import annotations

import urllib.request
from datetime import datetime, timezone

from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware

from .config import settings
from .schemas import (
    DeviationRequest,
    DeviationResponse,
    OutliersResponse,
    PositionSample,
    RouteCompareRequest,
    RouteCompareResponse,
    RoutePlanRequest,
    RoutePlanResponse,
    VRPRequest,
    VRPResponse,
)
from .adapters import ValhallaAdapter
from .services.compare import RoutingUnavailableError, compare_routes
from .services.detection import detect_deviation, detect_outliers
from .services.vrp import solve_vrp

app = FastAPI(
    title="Smart Fleet — routing-ai-service",
    version="0.1.0",
    description=(
        "Routage camion (Valhalla local, profil truck), élimination gabarit, "
        "écoles (PostGIS), trafic simulé, coût carburant, score explicable "
        "J(r) = wt·T + wc·C + ws·S + we·E, VRP OR-Tools et détection d'anomalies. "
        "Chaque réponse porte source et fraîcheur."
    ),
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health")
def health() -> dict:
    return {
        "status": "UP",
        "service": "routing-ai-service",
        "routing_source": _routing_source(),
    }


def _routing_source() -> str:
    """Indique si la source de routage active est « valhalla » ou « fallback_simule »."""
    try:
        status_url = settings.valhalla_url.rsplit("/", 1)[0] + "/status"
        with urllib.request.urlopen(status_url, timeout=2.0) as resp:
            if resp.status < 400:
                return "valhalla"
    except Exception:
        pass
    return "fallback_simule"


@app.post("/api/v1/routes/compare", response_model=RouteCompareResponse)
def routes_compare(request: RouteCompareRequest) -> RouteCompareResponse:
    """Compare au moins deux routes (cas directeur : Derb Omar → EMSI Roudani)."""
    try:
        return compare_routes(request)
    except RoutingUnavailableError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc


@app.post("/api/v1/routes/plan", response_model=RoutePlanResponse)
def routes_plan(request: RoutePlanRequest) -> RoutePlanResponse:
    """Calcule un trajet routier réel sans jamais produire de ligne de repli."""
    try:
        routes = ValhallaAdapter().route(
            request.origin,
            request.destination,
            request.truck,
            request.stops,
        )
    except Exception as exc:
        raise HTTPException(
            status_code=503,
            detail=f"Routage indisponible : Valhalla n’a pas pu calculer le trajet ({exc})",
        ) from exc

    if not routes or len(routes[0].points) < 2:
        raise HTTPException(
            status_code=503,
            detail="Routage indisponible : aucune géométrie routière valide n’a été renvoyée",
        )

    route = routes[0]
    if any(
        not (-90 <= lat <= 90 and -180 <= lon <= 180)
        for lat, lon in route.points
    ):
        raise HTTPException(
            status_code=503,
            detail="Routage indisponible : la géométrie renvoyée contient des coordonnées invalides",
        )
    geometry = route.geometry_geojson or {
        "type": "LineString",
        "coordinates": [[lon, lat] for lat, lon in route.points],
    }
    return RoutePlanResponse(
        geometry_geojson=geometry,
        geometry_polyline=route.polyline,
        distance_km=route.distance_km,
        duration_min=route.duration_min,
        source=route.source,
        meta={
            "source": route.source,
            "generated_at": datetime.now(timezone.utc),
            "simulated": False,
        },
    )


@app.post("/api/v1/vrp/solve", response_model=VRPResponse)
def vrp_solve(request: VRPRequest) -> VRPResponse:
    """VRP OR-Tools (5 à 20 points, capacité, fenêtres horaires)."""
    try:
        return solve_vrp(request)
    except RuntimeError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc


@app.post("/api/v1/detection/deviation", response_model=DeviationResponse)
def detection_deviation(request: DeviationRequest) -> DeviationResponse:
    """Détection heuristique de déviation par rapport à l'itinéraire planifié."""
    return detect_deviation(request)


@app.post("/api/v1/detection/outliers", response_model=OutliersResponse)
def detection_outliers(request: list[PositionSample]) -> OutliersResponse:
    """DBSCAN (heuristique) + Isolation Forest (modèle statistique) avec explication."""
    return detect_outliers(request)

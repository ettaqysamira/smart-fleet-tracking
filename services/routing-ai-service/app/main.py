"""routing-ai-service — API FastAPI (routage camion, scoring, VRP, détection)."""

from __future__ import annotations

import urllib.request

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
    VRPRequest,
    VRPResponse,
)
from .services.compare import compare_routes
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
    return compare_routes(request)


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
"""Schémas Pydantic stricts — routing-ai-service.

Toutes les réponses portent un bloc `meta` (source, fraîcheur, étiquette « simulé »).
Extra fields interdits (extra="forbid").
"""

from __future__ import annotations

from datetime import datetime
from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field, model_validator


class Meta(BaseModel):
    """Traçabilité de la donnée : source, fraîcheur, étiquette simulé."""
    model_config = ConfigDict(extra="forbid")

    source: str = Field(
        ...,
        description="Origine de la donnée (valhalla:8002, postgis:gis, fallback_simule, scoring:local, ...).",
    )
    generated_at: datetime = Field(..., description="Horodatage de génération (ISO 8601).")
    simulated: bool = Field(
        False, description="True si la donnée est simulée (jamais confondue avec du réel)."
    )


# ---------------------------------------------------------------------------
# Géométrie / véhicule
# ---------------------------------------------------------------------------
class PointLatLon(BaseModel):
    model_config = ConfigDict(extra="forbid")

    lat: float = Field(..., ge=-90, le=90)
    lon: float = Field(..., ge=-180, le=180)


class TruckProfile(BaseModel):
    model_config = ConfigDict(extra="forbid")

    height_m: float = Field(4.0, ge=0, le=6, description="Hauteur du camion (m).")
    weight_t: float = Field(40.0, ge=0, le=100, description="Poids total autorisé (t).")
    width_m: float = Field(2.6, ge=0, le=3, description="Largeur (m).")
    length_m: float = Field(16.5, ge=0, le=20, description="Longueur (m).")


class RestrictionFlag(BaseModel):
    model_config = ConfigDict(extra="forbid")

    restriction_type: str = Field(..., description="hauteur | poids | largeur | longueur | bloquante")
    blocked: bool = Field(False, description="True si la restriction élimine la route.")
    value_on_route: str | None = Field(None, description="Valeur lue sur le tronçon concerné.")
    limit_value: float | None = Field(
        None, description="Limite déclarée par la restriction (null si inconnue)."
    )
    source: str = Field("osm", description="osm | manuel | inconnue")
    freshness: str | None = Field(None, description="Date de relevé / source (extracted_at, verified_at).")


# ---------------------------------------------------------------------------
# Score multi-critères
# ---------------------------------------------------------------------------
class ScoreBreakdown(BaseModel):
    model_config = ConfigDict(extra="forbid")

    time_norm: float = Field(..., ge=0, le=1)
    cost_norm: float = Field(..., ge=0, le=1)
    risk_norm: float = Field(..., ge=0, le=1)
    school_norm: float = Field(..., ge=0, le=1)
    J: float = Field(..., ge=0, le=1, description="Score final normalisé (plus bas = meilleur).")
    weights: WeightsConfig


# ---------------------------------------------------------------------------
# Route enrichie
# ---------------------------------------------------------------------------
class SchoolNearby(BaseModel):
    model_config = ConfigDict(extra="forbid")

    name: str | None = None
    distance_m: float = Field(..., ge=0)


class TrafficProfile(BaseModel):
    model_config = ConfigDict(extra="forbid")

    hour: int = Field(..., ge=0, le=23)
    factor: float = Field(..., ge=0, description="Facteur multiplicateur de vitesse (1.0 = fluide).")
    source: str = "simulation-horaire"


class RouteCandidate(BaseModel):
    model_config = ConfigDict(extra="forbid")

    route_id: str = Field(..., description="Identifiant de la route (A / B / ...).")
    name: str
    geometry_polyline: str | None = Field(None, description="Polyline encodée (Valhalla) si disponible.")
    geometry_geojson: dict | None = Field(None, description="LineString GeoJSON du trajet routier.")
    distance_km: float = Field(..., ge=0)
    duration_min: float = Field(..., ge=0)
    fuel_cost_mad: float = Field(..., ge=0)
    schools_nearby: list[SchoolNearby] = Field(default_factory=list)
    school_count: int = Field(0, ge=0)
    school_risk: str = Field("faible", description="faible | moyenne | elevee")
    traffic: TrafficProfile
    compatible: bool = Field(True, description="False si une contrainte de gabarit élimine la route.")
    restriction_flags: list[RestrictionFlag] = Field(default_factory=list)
    unknown_restrictions: list[RestrictionFlag] = Field(
        default_factory=list,
        description="Restrictions signalées comme inconnues (jamais déclarées sûres).",
    )
    score: ScoreBreakdown | None = Field(
        None, description="Score J(r) rempli par l'étape de scoring."
    )
    justification: list[str] = Field(default_factory=list)


class WeightsConfig(BaseModel):
    model_config = ConfigDict(extra="forbid")

    wt: float = 0.40
    wc: float = 0.30
    ws: float = 0.15
    we: float = 0.15

    @model_validator(mode="after")
    def _sums_to_one(self) -> "WeightsConfig":
        if abs((self.wt + self.wc + self.ws + self.we) - 1.0) > 1e-6:
            raise ValueError("Les poids doivent sommer à 1,0.")
        return self


class RouteCompareRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    origin: PointLatLon
    stops: list[PointLatLon] = Field(default_factory=list, max_length=20)
    destination: PointLatLon
    truck: TruckProfile = Field(default_factory=TruckProfile)
    weights: WeightsConfig | None = Field(default_factory=WeightsConfig)
    fuel_price_mad_per_l: float | None = Field(None, ge=0)
    departure_hour: int | None = Field(None, ge=0, le=23)


class RoutePlanRequest(BaseModel):
    """Demande stricte d'un trajet routier unique, avec ordre des étapes."""

    model_config = ConfigDict(extra="forbid")

    origin: PointLatLon
    stops: list[PointLatLon] = Field(default_factory=list, max_length=20)
    destination: PointLatLon
    truck: TruckProfile = Field(default_factory=TruckProfile)


class RoutePlanResponse(BaseModel):
    """Géométrie routière réelle et métriques de la mission."""

    model_config = ConfigDict(extra="forbid")

    geometry_geojson: dict
    geometry_polyline: str | None = None
    distance_km: float = Field(..., ge=0)
    duration_min: float = Field(..., ge=0)
    source: str
    meta: Meta


class RouteCompareResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    routes: list[RouteCandidate]
    recommended_route_id: str | None = None
    weights: WeightsConfig = Field(default_factory=WeightsConfig)
    pricing: dict | None = Field(
        None, description="Détail du prix du carburant utilisé (prix, source)."
    )
    meta: Meta


# ---------------------------------------------------------------------------
# VRP (OR-Tools)
# ---------------------------------------------------------------------------
class VRPPoint(BaseModel):
    model_config = ConfigDict(extra="forbid")

    id: str
    lat: float = Field(..., ge=-90, le=90)
    lon: float = Field(..., ge=-180, le=180)
    demand: float | None = Field(None, ge=0)
    time_window_start: str | None = Field(None, description="HH:MM")
    time_window_end: str | None = Field(None, description="HH:MM")
    service_duration_min: int = Field(0, ge=0)


class VRPVehicle(BaseModel):
    model_config = ConfigDict(extra="forbid")

    id: str
    capacity: float | None = Field(None, ge=0)
    start_point_id: str | None = None
    end_point_id: str | None = None


class VRPRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    points: list[VRPPoint] = Field(..., min_length=5, max_length=20)
    vehicles: list[VRPVehicle] = Field(..., min_length=1)
    depot_point_id: str | None = None


class VRPLeg(BaseModel):
    model_config = ConfigDict(extra="forbid")

    from_point_id: str
    to_point_id: str
    distance_km: float
    duration_min: float


class VRPRoute(BaseModel):
    model_config = ConfigDict(extra="forbid")

    vehicle_id: str
    point_ids: list[str]
    legs: list[VRPLeg]
    total_distance_km: float
    total_duration_min: float
    total_demand: float | None = None


class VRPResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    routes: list[VRPRoute]
    total_cost_mad: float | None = Field(None, ge=0)
    unfulfilled_constraints: list[str] = Field(
        default_factory=list, description="Contraintes non satisfaites (fenêtres, capacités)."
    )
    solver: str = "ortools"
    meta: Meta


# ---------------------------------------------------------------------------
# Détection d'anomalies
# ---------------------------------------------------------------------------
class DeviationRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    planned_polyline: list[PointLatLon] = Field(..., min_length=2)
    actual_track: list[PointLatLon] = Field(..., min_length=1)
    threshold_m: float | None = Field(None, ge=0)


class DeviationSegment(BaseModel):
    model_config = ConfigDict(extra="forbid")

    point_index: int
    distance_to_planned_m: float


class DeviationResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    deviated: bool
    max_deviation_m: float
    threshold_m: float
    segments: list[DeviationSegment]
    kind: Literal["heuristic"] = "heuristic"
    explanation: str
    meta: Meta


class PositionSample(BaseModel):
    model_config = ConfigDict(extra="forbid")

    device_id: str | None = None
    lat: float = Field(..., ge=-90, le=90)
    lon: float = Field(..., ge=-180, le=180)
    ts: str | None = Field(None, description="ISO 8601")
    speed_kmh: float | None = Field(None, ge=0)


class OutliersResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    clusters: list[list[int]] = Field(
        default_factory=list,
        description="Indices des positions par cluster (DBSCAN = arrêts/halts).",
    )
    noise_indices: list[int] = Field(
        default_factory=list, description="Positions considérées comme bruit (outliers spatiaux)."
    )
    anomaly_scores: dict[int, float] = Field(
        default_factory=dict, description="Score d'anomalie par indice (Isolation Forest)."
    )
    method: str = Field("dbscan+isolation_forest")
    model_kind: Literal["heuristic", "model"] = Field(
        "heuristic", description="heuristic = règle/DBSCAN ; model = Isolation Forest validé."
    )
    model_version: str | None = Field(None, description="Version du modèle si model_kind == model.")
    explanation: str
    meta: Meta

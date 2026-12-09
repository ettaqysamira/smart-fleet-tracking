"""Détection : déviation (heuristique), DBSCAN (heuristique) et Isolation Forest (modèle)."""

from __future__ import annotations

import math
from datetime import datetime, timezone

from ..config import settings
from ..schemas import (
    DeviationRequest,
    DeviationResponse,
    DeviationSegment,
    Meta,
    OutliersResponse,
    PositionSample,
)


def haversine_m(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    R = 6_371_000.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * R * math.atan2(math.sqrt(a), math.sqrt(1 - a))


def _min_distance_to_polyline(lat: float, lon: float,
                              polyline: list[tuple[float, float]]) -> float:
    """Distance minimale du point à une polyligne (approximation par segments)."""
    best = float("inf")
    for i in range(len(polyline) - 1):
        a = polyline[i]
        b = polyline[i + 1]
        # projection du point sur le segment en coordonnées locales (approx. plane)
        dx, dy = b[1] - a[1], b[0] - a[0]
        seg2 = dx * dx + dy * dy
        if seg2 < 1e-12:
            best = min(best, haversine_m(lat, lon, a[0], a[1]))
            continue
        t = max(0.0, min(1.0, ((lon - a[1]) * dx + (lat - a[0]) * dy) / seg2))
        proj_lat = a[0] + t * dy
        proj_lon = a[1] + t * dx
        best = min(best, haversine_m(lat, lon, proj_lat, proj_lon))
    if best == float("inf") and polyline:
        best = haversine_m(lat, lon, polyline[0][0], polyline[0][1])
    return best


def detect_deviation(request: DeviationRequest) -> DeviationResponse:
    """Heuristique : distance maximale entre la trace réelle et l'itinéraire planifié."""
    threshold = request.threshold_m if request.threshold_m is not None \
        else settings.deviation_threshold_m
    planned = [(p.lat, p.lon) for p in request.planned_polyline]
    segments: list[DeviationSegment] = []
    for idx, point in enumerate(request.actual_track):
        d = _min_distance_to_polyline(point.lat, point.lon, planned)
        segments.append(DeviationSegment(point_index=idx, distance_to_planned_m=round(d, 1)))
    max_d = max(s.distance_to_planned_m for s in segments) if segments else 0.0
    deviated = max_d > threshold
    explanation = (
        f"Déviation maximale de {max_d:.0f} m (seuil {threshold:.0f} m) : "
        + ("le véhicule a quitté l'itinéraire planifié." if deviated
           else "la trace reste sur l'itinéraire planifié.")
    )
    return DeviationResponse(
        deviated=deviated,
        max_deviation_m=max_d,
        threshold_m=threshold,
        segments=segments,
        kind="heuristic",
        explanation=explanation,
        meta=Meta(source="heuristique:distance-polyligne",
                  generated_at=datetime.now(timezone.utc), simulated=False),
    )


def detect_outliers(positions: list[PositionSample]) -> OutliersResponse:
    """DBSCAN (heuristique, arrêts spatiaux) + Isolation Forest (modèle statistique)."""
    import numpy as np
    from sklearn.cluster import DBSCAN
    from sklearn.ensemble import IsolationForest

    coords = np.array([[p.lat, p.lon] for p in positions], dtype=float)
    eps_deg = settings.dbscan_eps_m / 111_000.0

    dbscan = DBSCAN(eps=eps_deg, min_samples=settings.dbscan_min_samples).fit(coords)
    labels = dbscan.labels_.tolist()
    clusters: dict[int, list[int]] = {}
    for idx, label in enumerate(labels):
        if label == -1:
            continue
        clusters.setdefault(label, []).append(idx)
    noise = [idx for idx, label in enumerate(labels) if label == -1]

    # Isolation Forest : anomalies dans les mouvements (vitesse) quand disponible.
    scores: dict[int, float] = {}
    model_kind = "heuristic"
    model_version = None
    if len(positions) >= 10:
        features = np.array(
            [[p.speed_kmh if p.speed_kmh is not None else 0.0,
              math.sin(math.radians(p.lat * 1000)), math.cos(math.radians(p.lon * 1000))]
             for p in positions], dtype=float)
        iso = IsolationForest(
            n_estimators=100,
            contamination=settings.isolation_contamination,
            random_state=42,
        ).fit(features)
        raw_scores = -iso.score_samples(features)  # plus grand = plus anormal
        lo, hi = float(raw_scores.min()), float(raw_scores.max())
        span = hi - lo if hi - lo > 1e-9 else 1.0
        scores = {idx: round(float((raw_scores[idx] - lo) / span), 4)
                  for idx in range(len(positions))}
        model_kind = "model"
        model_version = f"isoforest-v1-cont{settings.isolation_contamination}"

    explanation = (
        f"DBSCAN : {len(clusters)} cluster(s) (arrêts/halts), {len(noise)} position(s) bruit. "
        + ("Isolation Forest : scores d'anomalie calculés (modèle statistique non certifié)."
           if model_kind == "model" else
           "Isolation Forest inactif (moins de 10 positions) — résultats heuristiques uniquement.")
    )
    return OutliersResponse(
        clusters=list(clusters.values()),
        noise_indices=noise,
        anomaly_scores=scores,
        method="dbscan+isolation_forest",
        model_kind=model_kind,
        model_version=model_version,
        explanation=explanation,
        meta=Meta(source="heuristique+modele:sklearn",
                  generated_at=datetime.now(timezone.utc), simulated=False),
    )
"""Tests de la détection (heuristique déviation, DBSCAN, Isolation Forest)."""

from app.schemas import DeviationRequest, PointLatLon, PositionSample
from app.services.detection import detect_deviation, detect_outliers


def test_deviation_detectee():
    req = DeviationRequest(
        planned_polyline=[PointLatLon(lat=33.6, lon=-7.6), PointLatLon(lat=33.5, lon=-7.5)],
        actual_track=[PointLatLon(lat=33.6, lon=-7.6), PointLatLon(lat=34.2, lon=-7.0)],
        threshold_m=100,
    )
    res = detect_deviation(req)
    assert res.deviated is True
    assert res.max_deviation_m > 100
    assert res.kind == "heuristic"
    assert "Déviation maximale" in res.explanation


def test_pas_de_deviation():
    req = DeviationRequest(
        planned_polyline=[PointLatLon(lat=33.6, lon=-7.6), PointLatLon(lat=33.5, lon=-7.5)],
        actual_track=[PointLatLon(lat=33.59, lon=-7.59), PointLatLon(lat=33.51, lon=-7.51)],
        threshold_m=500,
    )
    res = detect_deviation(req)
    assert res.deviated is False


def test_outliers_dbscan_et_isolation_forest():
    positions = [{"lat": 33.6 + i * 0.0005, "lon": -7.6, "speed_kmh": 30.0} for i in range(12)]
    positions.append({"lat": 34.5, "lon": -6.0, "speed_kmh": 180.0})
    res = detect_outliers([PositionSample(**p) for p in positions])
    assert res.model_kind == "model"
    assert res.model_version is not None
    assert res.anomaly_scores
    assert isinstance(res.clusters, list)
    assert "DBSCAN" in res.explanation


def test_outliers_moins_de_10_positions_heuristique():
    positions = [{"lat": 33.6 + i * 0.001, "lon": -7.6, "speed_kmh": 30.0} for i in range(5)]
    res = detect_outliers([PositionSample(**p) for p in positions])
    assert res.model_kind == "heuristic"
    assert res.model_version is None
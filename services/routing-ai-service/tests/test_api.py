"""Tests API (TestClient) — critère : Derb Omar → EMSI Roudani ≥ 2 routes comparées."""

from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)

DERB_OMAR = {"lat": 33.6285, "lon": -7.6050}
EMSI_ROUDANI = {"lat": 33.5690, "lon": -7.5850}


def test_health():
    r = client.get("/health")
    assert r.status_code == 200
    assert r.json()["status"] == "UP"
    assert r.json()["routing_source"] in ("valhalla", "fallback_simule")


def test_compare_derb_omar_emsi_roudeni_deux_routes_avec_justification():
    r = client.post("/api/v1/routes/compare", json={
        "origin": DERB_OMAR,
        "destination": EMSI_ROUDANI,
        "truck": {"height_m": 4.0, "weight_t": 40, "width_m": 2.6, "length_m": 16.5},
    })
    assert r.status_code == 200
    body = r.json()
    assert len(body["routes"]) >= 2
    assert body["recommended_route_id"] in {route["route_id"] for route in body["routes"]}
    for route in body["routes"]:
        assert route["justification"], "chaque route doit être justifiée"
        assert 0 <= route["score"]["J"] <= 1
        assert route["traffic"]["source"] == "simulation-horaire"
    # Chaque réponse porte source et fraîcheur.
    assert "source" in body["meta"]
    assert "generated_at" in body["meta"]


def test_compare_poids_invalides_rejete():
    r = client.post("/api/v1/routes/compare", json={
        "origin": DERB_OMAR,
        "destination": EMSI_ROUDANI,
        "weights": {"wt": 0.5, "wc": 0.5, "ws": 0.5, "we": 0.5},
    })
    assert r.status_code == 422


def test_compare_champ_inconnu_rejete():
    r = client.post("/api/v1/routes/compare", json={
        "origin": DERB_OMAR,
        "destination": EMSI_ROUDANI,
        "inconnu": True,
    })
    assert r.status_code == 422


def test_detection_deviation_heuristique():
    r = client.post("/api/v1/detection/deviation", json={
        "planned_polyline": [DERB_OMAR, EMSI_ROUDANI],
        "actual_track": [{"lat": 33.6, "lon": -7.6}, {"lat": 33.7, "lon": -7.8}],
        "threshold_m": 200,
    })
    assert r.status_code == 200
    body = r.json()
    assert body["kind"] == "heuristic"
    assert body["deviated"] is True
    assert body["meta"]["source"].startswith("heuristique")


def test_detection_outliers_avec_modele():
    positions = [{"lat": 33.6 + i * 0.001, "lon": -7.6, "ts": None, "speed_kmh": 30 + i}
                 for i in range(12)]
    positions.append({"lat": 34.5, "lon": -6.5, "ts": None, "speed_kmh": 180})
    r = client.post("/api/v1/detection/outliers", json=positions)
    assert r.status_code == 200
    body = r.json()
    assert body["model_kind"] == "model"
    assert body["model_version"] is not None
    assert body["anomaly_scores"]
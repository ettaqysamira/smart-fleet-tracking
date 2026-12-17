"""Tests du générateur : étiquetage « simulé », 100 véhicules, profil horaire."""

from datetime import datetime, timezone
from pathlib import Path

from simulator.config import SimConfig
from simulator.generator import Simulator
from simulator.routes import RoutePlanner


def _sim(vehicles: int = 5, seed: int = 42) -> Simulator:
    cfg = SimConfig(vehicles=vehicles, frequency_sec=10, base_speed_kmh=40, seed=seed)
    planner = RoutePlanner(valhalla_url="http://valhalla:8002/route")
    return Simulator(config=cfg, route_planner=planner)


def test_positions_toutes_etiquetessimulees():
    sim = _sim()
    start = datetime(2025, 6, 1, 8, 0, tzinfo=timezone.utc)
    out = []
    sim.generate_vehicle_stream(0, start, 10, out.append, stop_after=20)
    assert out, "au moins une position générée"
    for pos in out:
        assert pos["simulated"] is True
        assert pos["source"] == "simulateur"
        assert pos["deviceId"].startswith("SIM-")


def test_100_vehicules_generes():
    sim = _sim(vehicles=100)
    start = datetime(2025, 6, 1, 8, 0, tzinfo=timezone.utc)
    devices = set()
    for v in range(100):
        out = []
        sim.generate_vehicle_stream(v, start, 10, out.append, stop_after=5)
        for pos in out:
            devices.add(pos["deviceId"])
    assert len(devices) == 100


def test_profil_horaire_modere_la_vitesse():
    sim = _sim(seed=7)
    start = datetime(2025, 6, 1, 8, 0, tzinfo=timezone.utc)  # 8h = pointe matin
    out = []
    sim.generate_vehicle_stream(0, start, 10, out.append, stop_after=30)
    speeds = [p["speedKmh"] for p in out]
    # Vitesse de base 40 km/h × facteur 0.5 (8h) ± bruit → nettement < 40
    assert max(speeds) < 40


def test_positions_dans_la_bbox_casablanca():
    sim = _sim()
    start = datetime(2025, 6, 1, 8, 0, tzinfo=timezone.utc)
    out = []
    sim.generate_vehicle_stream(0, start, 10, out.append, stop_after=20)
    for pos in out:
        assert 33.4 < pos["lat"] < 33.8
        assert -7.9 < pos["lon"] < -7.3


def test_manifeste_json_contient_les_routes_et_les_arrets():
    fleet_file = Path(__file__).parents[2] / "data" / "config" / "fleet-demo.json"
    planner = RoutePlanner(fleet_file=str(fleet_file))

    assert len(planner.fleet_routes) == 12
    assert planner.fleet_routes[0] == ["derb_omar", "maarif", "emsi_roudani"]

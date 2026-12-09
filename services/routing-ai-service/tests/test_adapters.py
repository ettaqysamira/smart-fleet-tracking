"""Tests des adaptateurs (Valhalla mocké + fallback simulé)."""

import json
import urllib.request
from unittest import mock

from app.adapters.fallback import FallbackAdapter
from app.adapters.valhalla import ValhallaAdapter, _decode_polyline
from app.schemas import PointLatLon, TruckProfile

ORIGIN = PointLatLon(lat=33.6285, lon=-7.6050)
DEST = PointLatLon(lat=33.5690, lon=-7.5850)
TRUCK = TruckProfile()


def test_fallback_deux_routes_simulees():
    routes = FallbackAdapter().route(ORIGIN, DEST, TRUCK)
    assert len(routes) == 2
    for r in routes:
        assert r.simulated is True
        assert r.source == "fallback_simule"
        assert r.distance_km > 0
    # La variante avec détour est plus longue que la ligne droite.
    assert routes[1].distance_km > routes[0].distance_km


def test_decode_polyline():
    pts = _decode_polyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
    assert len(pts) == 3
    assert abs(pts[0][0] - 38.5) < 1e-4


def test_valhalla_route_avec_gabarit():
    payload = {
        "trip": {
            "summary": {"length": 12.5, "time": 900},
            "legs": [{"shape": "_p~iF~ps|U_ulLnnqC_mqNvxq`@"}],
        }
    }
    resp = mock.MagicMock()
    resp.__enter__.return_value.read.return_value = json.dumps(payload).encode()
    with mock.patch.object(urllib.request, "urlopen", return_value=resp) as m:
        routes = ValhallaAdapter().route(ORIGIN, DEST, TRUCK)
    assert len(routes) == 1
    assert routes[0].source == "valhalla:8002"
    assert routes[0].simulated is False
    assert routes[0].distance_km == 12.5
    # Le gabarit du camion est bien transmis à Valhalla.
    sent = json.loads(m.call_args[0][0].data.decode())
    assert sent["costing"] == "truck"
    assert sent["costing_options"]["truck"]["height"] == TRUCK.height_m
    assert sent["costing_options"]["truck"]["weight"] == TRUCK.weight_t


def test_valhalla_indisponible_leve():
    import urllib.error
    with mock.patch.object(urllib.request, "urlopen",
                           side_effect=urllib.error.URLError("refusé")):
        try:
            ValhallaAdapter().route(ORIGIN, DEST, TRUCK)
            assert False, "une exception est attendue"
        except urllib.error.URLError:
            pass
"""Tests du client Valhalla (réseau mocké) et du décodage de polyline."""

import json
import urllib.request
from unittest import mock

from simulator.polyline import decode
from simulator.valhalla_client import ValhallaClient


def _route_response(shape: str) -> bytes:
    return json.dumps({"trip": {"legs": [{"shape": shape}]}}).encode("utf-8")


def test_decode_polyline_simple():
    # Polyline encodée de (38.5, -120.2) → (40.7, -120.95) → (43.252, -126.453)
    points = decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
    assert len(points) == 3
    assert abs(points[0][0] - 38.5) < 1e-4
    assert abs(points[0][1] + 120.2) < 1e-4
    assert abs(points[2][0] - 43.252) < 1e-4


def test_valhalla_route_retourne_polyline():
    client = ValhallaClient(base_url="http://valhalla:8002/route")
    resp = mock.MagicMock()
    resp.__enter__.return_value.read.return_value = _route_response("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
    with mock.patch.object(urllib.request, "urlopen", return_value=resp):
        points = client.route((38.5, -120.2), (43.252, -126.453))
    assert len(points) == 3
    assert points[0] == (38.5, -120.2)


def test_valhalla_indisponible_retourne_ligne_droite():
    client = ValhallaClient(base_url="http://valhalla:8002/route")
    with mock.patch.object(urllib.request, "urlopen", side_effect=urllib.error.URLError("refusé")):
        points = client.route((33.6285, -7.6050), (33.5690, -7.5850))
    assert points == [(33.6285, -7.6050), (33.5690, -7.5850)]
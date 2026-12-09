"""Adaptateur Valhalla local (routage camion, profil truck + gabarit)."""

from __future__ import annotations

import json
import urllib.error
import urllib.request

from ..config import settings
from ..schemas import PointLatLon, TruckProfile
from .base import RawRoute


def _decode_polyline(encoded: str) -> list[tuple[float, float]]:
    """Décode une polyline encodée (précision 1e5) en (lat, lon)."""
    points: list[tuple[float, float]] = []
    index = 0
    lat = 0
    lng = 0
    while index < len(encoded):
        for coord in (lat, lng):
            shift = 0
            result = 0
            while True:
                byte = ord(encoded[index]) - 63
                index += 1
                result |= (byte & 0x1F) << shift
                shift += 5
                if byte < 0x20:
                    break
            d = ~(result >> 1) if (result & 1) else (result >> 1)
            if coord is lat:
                lat += d
            else:
                lng += d
        points.append((lat / 1e5, lng / 1e5))
    return points


class ValhallaAdapter:
    """Appelle Valhalla local avec le coût `truck` et le gabarit du véhicule."""

    name = "valhalla:8002"

    def route(
        self,
        origin: PointLatLon,
        destination: PointLatLon,
        truck: TruckProfile,
    ) -> list[RawRoute]:
        payload = {
            "locations": [
                {"lat": origin.lat, "lon": origin.lon},
                {"lat": destination.lat, "lon": destination.lon},
            ],
            "costing": "truck",
            "costing_options": {
                "truck": {
                    "height": truck.height_m,
                    "width": truck.width_m,
                    "length": truck.length_m,
                    "weight": truck.weight_t,
                }
            },
            "alternates": 2,
            "directions_options": {"units": "kilometers"},
        }
        req = urllib.request.Request(
            settings.valhalla_url,
            data=json.dumps(payload).encode("utf-8"),
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=settings.valhalla_timeout_s) as resp:
            data = json.loads(resp.read().decode("utf-8"))

        trips = [data["trip"]]
        for alt in data["trip"].get("alternates", []):
            trips.append(alt)

        routes: list[RawRoute] = []
        for i, trip in enumerate(trips):
            leg = trip["legs"][0]
            shape = leg.get("shape")
            summary = trip.get("summary", {})
            routes.append(
                RawRoute(
                    route_id=chr(ord("A") + i),
                    name=f"Route {chr(ord('A') + i)} (Valhalla truck)",
                    distance_km=float(summary.get("length", 0.0)),
                    duration_min=float(summary.get("time", 0.0)) / 60.0,
                    polyline=shape,
                    points=_decode_polyline(shape) if shape else [],
                    source="valhalla:8002",
                    simulated=False,
                )
            )
        return routes
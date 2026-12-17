"""Adaptateur Valhalla local (routage camion, profil truck + gabarit)."""

from __future__ import annotations

import json
import urllib.error
import urllib.request

from ..config import settings
from ..schemas import PointLatLon, TruckProfile
from .base import RawRoute


def _decode_polyline(encoded: str, precision: int = 5) -> list[tuple[float, float]]:
    """Décode une polyline encodée en (lat, lon).

    Le paramètre par défaut conserve la compatibilité avec les anciennes
    fixtures Google/polyline5. Valhalla est appelé explicitement en polyline6
    dans :meth:`ValhallaAdapter.route`.
    """
    points: list[tuple[float, float]] = []
    index = 0
    lat = 0
    lng = 0
    while index < len(encoded):
        for is_latitude in (True, False):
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
            if is_latitude:
                lat += d
            else:
                lng += d
        factor = 10**precision
        points.append((lat / factor, lng / factor))
    return points


class ValhallaAdapter:
    """Appelle Valhalla local avec le coût `truck` et le gabarit du véhicule."""

    name = "valhalla:8002"

    def route(
        self,
        origin: PointLatLon,
        destination: PointLatLon,
        truck: TruckProfile,
        stops: list[PointLatLon] | None = None,
    ) -> list[RawRoute]:
        payload = {
            "locations": [
                {"lat": point.lat, "lon": point.lon}
                for point in [origin, *(stops or []), destination]
            ],
            "costing": "truck",
            "shape_format": "polyline6",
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
            legs = trip.get("legs", [])
            shapes = [leg.get("shape") for leg in legs if leg.get("shape")]
            shape = shapes[0] if len(shapes) == 1 else None
            decoded_points: list[tuple[float, float]] = []
            for leg_index, leg_shape in enumerate(shapes):
                leg_points = _decode_polyline(leg_shape, precision=6)
                decoded_points.extend(leg_points if leg_index == 0 else leg_points[1:])
            summary = trip.get("summary", {})
            routes.append(
                RawRoute(
                    route_id=chr(ord("A") + i),
                    name=f"Route {chr(ord('A') + i)} (Valhalla truck)",
                    distance_km=float(summary.get("length", 0.0)),
                    duration_min=float(summary.get("time", 0.0)) / 60.0,
                    polyline=shape,
                    geometry_geojson={
                        "type": "LineString",
                        "coordinates": [[lon, lat] for lat, lon in decoded_points],
                    } if decoded_points else None,
                    points=decoded_points,
                    source="valhalla:8002",
                    simulated=False,
                )
            )
        return routes

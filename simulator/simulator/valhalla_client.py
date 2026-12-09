"""Clients de routage camion : Valhalla local, puis OSRM/OSM en secours."""

from __future__ import annotations

import json
import urllib.error
import urllib.request
from typing import Optional

from .polyline import decode


class ValhallaClient:
    def __init__(self, base_url: Optional[str] = None, timeout: float = 10.0):
        self.base_url = base_url or "http://valhalla:8002/route"
        self.timeout = timeout

    def _osrm_route(self, start: tuple[float, float], end: tuple[float, float]) -> list[tuple[float, float]]:
        """Demande une géométrie routière publique à OSRM (données OSM)."""
        url = (
            "https://router.project-osrm.org/route/v1/driving/"
            f"{start[1]},{start[0]};{end[1]},{end[0]}"
            "?overview=full&geometries=geojson"
        )
        req = urllib.request.Request(url, headers={"Accept": "application/json"})
        with urllib.request.urlopen(req, timeout=self.timeout) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        coordinates = data["routes"][0]["geometry"]["coordinates"]
        points = [(float(point[1]), float(point[0])) for point in coordinates if len(point) >= 2]
        if len(points) < 2:
            raise ValueError("OSRM n'a pas renvoyé une géométrie exploitable")
        return points

    def route(self, start: tuple[float, float], end: tuple[float, float]) -> list[tuple[float, float]]:
        """Retourne la liste des points (lat, lon) de l'itinéraire camion."""
        payload = json.dumps({
            "locations": [
                {"lat": start[0], "lon": start[1]},
                {"lat": end[0], "lon": end[1]},
            ],
            "costing": "truck",
            "directions_options": {"units": "kilometers"},
        }).encode("utf-8")
        try:
            req = urllib.request.Request(
                self.base_url,
                data=payload,
                headers={"Content-Type": "application/json"},
                method="POST",
            )
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                data = json.loads(resp.read().decode("utf-8"))
            shape = data["trip"]["legs"][0]["shape"]
            return decode(shape)
        except Exception as exc:
            try:
                points = self._osrm_route(start, end)
                print(f"[SIMULÉ] Valhalla indisponible ({exc}), route OSRM/OSM utilisée")
                return points
            except Exception as osrm_exc:
                # Dernier secours explicite : la carte ne doit pas bloquer si les
                # moteurs de routage ne sont pas accessibles dans Docker.
                print(f"[SIMULÉ] Valhalla et OSRM indisponibles ({osrm_exc}), tracé en ligne droite")
                return [start, end]

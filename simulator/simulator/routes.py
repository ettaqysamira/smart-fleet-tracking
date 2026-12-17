"""Itinéraires Casablanca sur vraies routes (Valhalla/OSRM)."""

from __future__ import annotations

import json
import os
from typing import Optional

from .valhalla_client import ValhallaClient

# Waypoints Casablanca (WGS84) placés sur la zone urbaine terrestre.
# Les anciennes coordonnées de Derb Omar et d'Aïn Sebaâ plaçaient des véhicules
# hors de la ville, ce qui rendait la ligne de secours trompeuse sur la carte.
CASABLANCA_WAYPOINTS = [
    ("derb_omar", 33.5880, -7.6120, "Derb Omar"),
    ("emsi_roudani", 33.5777, -7.6372, "EMSI Roudani"),
    ("casa_port", 33.6047, -7.6239, "Port de Casablanca"),
    ("ain_sebaa", 33.6040, -7.5400, "Ain Sebaâ"),
    ("maarif", 33.5900, -7.6250, "Maârif"),
]

WAYPOINTS = {name: (lat, lon) for name, lat, lon, _ in CASABLANCA_WAYPOINTS}
LABELS = {name: label for name, _, _, label in CASABLANCA_WAYPOINTS}

# Itinéraires de démonstration : chaque véhicule a un départ et un arrêt
# différents, tous calculés sur le réseau routier de Casablanca.
VEHICLE_ROUTES = [
    ("derb_omar", "emsi_roudani"),  # Derb Omar -> EMSI Roudani
    ("casa_port", "maarif"),        # Casa Port -> Maarif
    ("ain_sebaa", "emsi_roudani"),  # Ain Sebaa -> EMSI Roudani
    ("derb_omar", "casa_port"),     # Derb Omar -> Casa Port
    ("maarif", "ain_sebaa"),        # Maarif -> Ain Sebaa
    ("casa_port", "ain_sebaa"),     # Casa Port -> Ain Sebaa
    ("emsi_roudani", "casa_port"),  # EMSI Roudani -> Casa Port
    ("ain_sebaa", "derb_omar"),     # Ain Sebaa -> Derb Omar
    ("casa_port", "emsi_roudani"),  # Casa Port -> EMSI Roudani
    ("maarif", "casa_port"),        # Maarif -> Casa Port
    ("emsi_roudani", "ain_sebaa"),  # EMSI Roudani -> Ain Sebaa
    ("derb_omar", "ain_sebaa"),     # Derb Omar -> Ain Sebaa
]


def load_points(path: str) -> dict:
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except (FileNotFoundError, json.JSONDecodeError):
        return {}


def resolve_waypoints(points_file: Optional[str]) -> None:
    """Surcharge les waypoints par le fichier points.json s'il est présent."""
    if not points_file:
        return
    data = load_points(points_file)
    for name, info in data.items():
        if name in WAYPOINTS:
            WAYPOINTS[name] = (float(info["lat"]), float(info["lon"]))


class RoutePlanner:
    def __init__(self, valhalla_url: Optional[str] = None,
                 points_file: Optional[str] = None,
                 fleet_file: Optional[str] = None):
        self.client = ValhallaClient(valhalla_url)
        resolve_waypoints(points_file)
        self.fleet_routes = self._load_fleet_routes(fleet_file)

    @staticmethod
    def _load_fleet_routes(path: Optional[str]) -> list[list[str]]:
        """Lit les séquences départ → arrêts → arrivée du manifeste JSON."""
        if not path:
            return []
        candidate_paths = [path]
        if not os.path.isabs(path):
            candidate_paths.append(os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", path)))
        data = None
        for candidate in candidate_paths:
            try:
                with open(candidate, encoding="utf-8") as f:
                    data = json.load(f)
                break
            except (FileNotFoundError, json.JSONDecodeError, OSError):
                continue
        if not isinstance(data, dict):
            return []

        routes: list[list[str]] = []
        for vehicle in data.get("vehicles", []):
            route = vehicle.get("route", {})
            departure = route.get("departure", {}).get("id")
            arrival = route.get("arrival", {}).get("id")
            stops = [stop.get("id") for stop in route.get("stops", [])]
            sequence = [departure, *stops, arrival]
            if len(sequence) >= 2 and all(name in WAYPOINTS for name in sequence):
                routes.append(sequence)
        return routes

    def route(self, from_name: str, to_name: str) -> list[tuple[float, float]]:
        if from_name not in WAYPOINTS or to_name not in WAYPOINTS:
            raise ValueError(f"Waypoints inconnus: {from_name}, {to_name}")
        return self.client.route(WAYPOINTS[from_name], WAYPOINTS[to_name])

    def casablanca_main(self) -> list[tuple[float, float]]:
        """Cas directeur : Derb Omar → EMSI Roudani."""
        return self.route("derb_omar", "emsi_roudani")

    def vehicle_route(self, vehicle_index: int) -> list[tuple[float, float]]:
        """Retourne le trajet routier assigné à un véhicule de démonstration."""
        routes = self.fleet_routes or [[start, end] for start, end in VEHICLE_ROUTES]
        waypoint_names = routes[vehicle_index % len(routes)]
        points: list[tuple[float, float]] = []
        for start_name, end_name in zip(waypoint_names, waypoint_names[1:]):
            segment = self.route(start_name, end_name)
            points.extend(segment if not points else segment[1:])
        return points

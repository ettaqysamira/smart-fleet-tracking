"""Itinéraires Casablanca sur vraies routes (Valhalla) avec dégradée ligne droite."""

from __future__ import annotations

import json
import os
from typing import Optional

from .valhalla_client import ValhallaClient

# Waypoints Casablanca (coordonnées approximatives WGS84, à affiner par géocodage OSM).
CASABLANCA_WAYPOINTS = [
    ("derb_omar", 33.6285, -7.6050, "Derb Omar"),
    ("emsi_roudani", 33.5690, -7.5850, "EMSI Roudani"),
    ("casa_port", 33.6047, -7.6239, "Port de Casablanca"),
    ("ain_sebaa", 33.5695, -7.6460, "Ain Sebaâ"),
    ("maarif", 33.5900, -7.6250, "Maârif"),
]

WAYPOINTS = {name: (lat, lon) for name, lat, lon, _ in CASABLANCA_WAYPOINTS}
LABELS = {name: label for name, _, _, label in CASABLANCA_WAYPOINTS}

# Itinéraires de démonstration : chaque véhicule a un départ et un arrêt
# différents, tous calculés sur le réseau routier de Casablanca.
VEHICLE_ROUTES = [
    ((33.6285, -7.6050), (33.5690, -7.5850)),  # Derb Omar -> EMSI Roudani
    ((33.6047, -7.6239), (33.5900, -7.6250)),  # Casa Port -> Maarif
    ((33.5695, -7.6460), (33.5690, -7.5850)),  # Ain Sebaa -> EMSI Roudani
    ((33.6285, -7.6050), (33.6047, -7.6239)),  # Derb Omar -> Casa Port
    ((33.5900, -7.6250), (33.5695, -7.6460)),  # Maarif -> Ain Sebaa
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
    def __init__(self, valhalla_url: Optional[str] = None, points_file: Optional[str] = None):
        self.client = ValhallaClient(valhalla_url)
        resolve_waypoints(points_file)

    def route(self, from_name: str, to_name: str) -> list[tuple[float, float]]:
        if from_name not in WAYPOINTS or to_name not in WAYPOINTS:
            raise ValueError(f"Waypoints inconnus: {from_name}, {to_name}")
        return self.client.route(WAYPOINTS[from_name], WAYPOINTS[to_name])

    def casablanca_main(self) -> list[tuple[float, float]]:
        """Cas directeur : Derb Omar → EMSI Roudani."""
        return self.route("derb_omar", "emsi_roudani")

    def vehicle_route(self, vehicle_index: int) -> list[tuple[float, float]]:
        """Retourne le trajet routier assigné à un véhicule de démonstration."""
        start, end = VEHICLE_ROUTES[vehicle_index % len(VEHICLE_ROUTES)]
        return self.client.route(start, end)

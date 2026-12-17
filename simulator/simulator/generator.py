"""Génération de flux de positions pour N véhicules sur les vraies routes."""

from __future__ import annotations

import json
import math
import random
import time
from concurrent.futures import Future, ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from typing import Callable, Optional

from .anomalies import AnomalyRates, choose_anomalies, inject_deviation, inject_speeding, inject_stop
from .config import SimConfig, from_env
from .labels import SOURCE, SIMULATED, traffic_factor
from .routes import RoutePlanner


def haversine_meters(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    R = 6_371_000.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * R * math.atan2(math.sqrt(a), math.sqrt(1 - a))


def bearing(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dl = math.radians(lon2 - lon1)
    y = math.sin(dl) * math.cos(p2)
    x = math.cos(p1) * math.sin(p2) - math.sin(p1) * math.cos(p2) * math.cos(dl)
    return (math.degrees(math.atan2(y, x)) + 360) % 360


class Simulator:
    def __init__(self, config: Optional[SimConfig] = None,
                 route_planner: Optional[RoutePlanner] = None):
        self.config = config or from_env()
        self.planner = route_planner or RoutePlanner(
            valhalla_url=self.config.valhalla_url,
            fleet_file=self.config.fleet_file,
        )
        self.rng = random.Random(self.config.seed)
        self.routes: dict[str, list[tuple[float, float]]] = {}

    @classmethod
    def from_env(cls) -> "Simulator":
        return cls()

    def _rates(self) -> AnomalyRates:
        return AnomalyRates(
            speeding_pct=self.config.anomaly_speeding_pct,
            stop_pct=self.config.anomaly_stop_pct,
            deviation_pct=self.config.anomaly_deviation_pct,
            signal_loss_pct=self.config.anomaly_signal_loss_pct,
        )

    def _route_for(self, vehicle_index: int) -> list[tuple[float, float]]:
        key = f"vehicle:{vehicle_index}"
        if key not in self.routes:
            self.routes[key] = self.planner.vehicle_route(vehicle_index)
        return self.routes[key]

    @staticmethod
    def _sample_route(points: list[tuple[float, float]], step_m: float) -> list[tuple[float, float]]:
        """Ré-échantillonne la polyline tous les `step_m` mètres (parcours cumulé)."""
        if len(points) < 2:
            return points
        samples = [points[0]]
        remaining = step_m
        for i in range(1, len(points)):
            a = points[i - 1]
            b = points[i]
            seg = haversine_meters(a[0], a[1], b[0], b[1])
            while seg > 0 and remaining <= seg:
                frac = remaining / seg
                lat = a[0] + (b[0] - a[0]) * frac
                lon = a[1] + (b[1] - a[1]) * frac
                samples.append((lat, lon))
                a = (lat, lon)
                seg -= remaining
                remaining = step_m
            remaining -= seg
        samples.append(points[-1])
        return samples

    def _positions_for_vehicle(self, vehicle_index: int, start_at: datetime,
                               steps: int, interval_sec: int,
                               anomalies: dict[str, bool]) -> list[dict]:
        points = self._route_for(vehicle_index)
        step_m = max(10.0, self.config.base_speed_kmh / 3.6 * interval_sec)
        samples = self._sample_route(points, step_m)
        n = min(steps, max(1, len(samples)))
        hour = start_at.hour
        base_speed = self.config.base_speed_kmh
        speeds = [max(5.0, traffic_factor(hour) * base_speed * (0.9 + 0.2 * self.rng.random()))
                  for _ in range(n)]

        if anomalies["speeding"]:
            inject_speeding(speeds, n // 3, max(1, n // 10), factor=1.7)
        if anomalies["deviation"] and n > 3:
            samples = inject_deviation(samples, n // 2, offset_m=400.0)

        positions: list[dict] = []
        for i in range(n):
            lat, lon = samples[i] if i < len(samples) else samples[-1]
            nxt = samples[min(i + 1, len(samples) - 1)]
            head = bearing(lat, lon, nxt[0], nxt[1])
            positions.append({
                "deviceId": f"SIM-{vehicle_index:03d}",
                "lat": round(lat, 6),
                "lon": round(lon, 6),
                "speedKmh": round(speeds[i], 1),
                "heading": round(head, 1),
                "recordedAt": (start_at + timedelta(seconds=i * interval_sec))
                              .strftime("%Y-%m-%dT%H:%M:%SZ"),
                "source": SOURCE,
                "simulated": SIMULATED,
            })

        if anomalies["stop"]:
            inject_stop(positions, n // 2, duration_minutes=20, interval_sec=interval_sec)

        if anomalies["signal_loss"]:
            # Perte de signal : aucune position émise sur une tranche.
            for i in range(n // 2 + 5, min(n, n // 2 + 12)):
                if i < len(positions):
                    positions[i] = None
        return [p for p in positions if p is not None]

    def generate_vehicle_stream(self, vehicle_index: int, start_at: datetime,
                                interval_sec: int, send: Callable[[dict], None],
                                stop_after: Optional[int] = None) -> int:
        """Génère et envoie les positions d'un véhicule ; retourne le nombre émis."""
        anomalies = choose_anomalies(self.rng, self._rates())
        steps = stop_after or max(1, 16 * 60 // interval_sec)
        positions = self._positions_for_vehicle(vehicle_index, start_at, steps,
                                                interval_sec, anomalies)
        for pos in positions:
            send(pos)
        return len(positions)

    def run_live(self, vehicles: Optional[int] = None,
                 frequency_sec: Optional[int] = None,
                 send: Optional[Callable[[dict], None]] = None) -> None:
        """Flux en direct (blocant) : un cycle `frequency_sec` secondes par round."""
        vehicles = vehicles or self.config.vehicles
        frequency_sec = frequency_sec or self.config.frequency_sec
        step_m = max(10.0, self.config.base_speed_kmh / 3.6 * frequency_sec)
        routes = {v: self._sample_route(self._route_for(v), step_m) for v in range(vehicles)}
        phases = {v: v % max(1, 2 * len(routes[v]) - 2) for v in range(vehicles)}
        in_flight: dict[str, Future] = {}

        def report_send_result(future: Future, device_id: str) -> None:
            if in_flight.get(device_id) is future:
                in_flight.pop(device_id, None)
            try:
                future.result()
            except Exception as exc:
                print(f"[SIMULÉ] Échec injection {device_id}: {exc}")

        with ThreadPoolExecutor(max_workers=max(1, vehicles), thread_name_prefix="gps") as executor:
            while True:
                cycle_started = time.monotonic()
                start_at = datetime.now(timezone.utc)
                for v in range(vehicles):
                    samples = routes[v]
                    if len(samples) < 2:
                        continue
                    period = 2 * len(samples) - 2
                    phase = phases[v] % period
                    returning = phase >= len(samples)
                    i = phase if not returning else period - phase
                    nxt_index = i - 1 if returning or i == len(samples) - 1 else i + 1
                    lat, lon = samples[i]
                    nxt = samples[nxt_index]
                    speed = traffic_factor(start_at.hour) * self.config.base_speed_kmh * (0.9 + 0.2 * self.rng.random())
                    anomalies = choose_anomalies(self.rng, self._rates())
                    if anomalies["speeding"]:
                        speed *= 1.7
                    if anomalies["stop"]:
                        speed = 0.0
                    else:
                        phases[v] = (phase + 1) % period
                    if anomalies["signal_loss"]:
                        continue
                    pos = {
                        "deviceId": f"SIM-{v:03d}",
                        "lat": round(lat, 6),
                        "lon": round(lon, 6),
                        "speedKmh": round(speed, 1),
                        "heading": round(bearing(lat, lon, nxt[0], nxt[1]), 1),
                        "recordedAt": start_at.strftime("%Y-%m-%dT%H:%M:%SZ"),
                        "source": SOURCE,
                        "simulated": SIMULATED,
                    }
                    if send:
                        device_id = pos["deviceId"]
                        pending = in_flight.get(device_id)
                        if pending is None or pending.done():
                            future = executor.submit(send, pos)
                            in_flight[device_id] = future
                            future.add_done_callback(
                                lambda result, current_device=device_id: report_send_result(result, current_device)
                            )
                remaining = frequency_sec - (time.monotonic() - cycle_started)
                if remaining > 0:
                    time.sleep(remaining)

    def generate_history(self, weeks: Optional[int] = None,
                         output: str = "simulation_history.jsonl") -> int:
        """Génère un historique multi-semaines (passé) pour l'entraînement IA."""
        weeks = weeks or self.config.history_weeks
        total = 0
        now = datetime.now(timezone.utc)
        steps_per_day = max(1, 12 * 60 // self.config.frequency_sec)  # 08:00–20:00
        with open(output, "w", encoding="utf-8") as f:
            for week in range(weeks):
                for day in range(7):
                    base = now - timedelta(days=week * 7 + day + 1)
                    day_start = base.replace(hour=8, minute=0, second=0, microsecond=0)
                    for v in range(self.config.vehicles):
                        positions = self._positions_for_vehicle(
                            v, day_start, steps_per_day, self.config.frequency_sec,
                            choose_anomalies(self.rng, self._rates()))
                        for pos in positions:
                            f.write(json.dumps(pos, ensure_ascii=False) + "\n")
                            total += 1
        print(f"[SIMULÉ] {total} positions écrites dans {output} ({weeks} semaine(s))")
        return total

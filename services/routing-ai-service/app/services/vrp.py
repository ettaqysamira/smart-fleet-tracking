"""VRP (OR-Tools) : capacité, fenêtres horaires, 5 à 20 points.

Renvoie le coût et la liste des contraintes non satisfaites. OR-Tools est
une dépendance optionnelle : son absence lève une erreur claire (503 côté
contrôleur) plutôt qu'un échec silencieux.
"""

from __future__ import annotations

import math
from datetime import datetime, timezone

from ..schemas import Meta, VRPRequest, VRPResponse, VRPRoute, VRPVehicle, VRPLeg


def haversine_km(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    R = 6371.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * R * math.atan2(math.sqrt(a), math.sqrt(1 - a))


def solve_vrp(request: VRPRequest) -> VRPResponse:
    points = {p.id: p for p in request.points}
    ids = [p.id for p in request.points]
    depot_id = request.depot_point_id or ids[0]
    if depot_id not in points:
        depot_id = ids[0]
    n = len(ids)

    # Matrice des distances (km) et durées approximées (vitesse 40 km/h).
    dist = [[haversine_km(points[a].lat, points[a].lon, points[b].lat, points[b].lon)
             for b in ids] for a in ids]

    try:
        from ortools.constraint_solver import routing_enums_pb2
        from ortools.constraint_solver import pywrapcp
    except ImportError as exc:
        raise RuntimeError("ortools n'est pas installé ; le solveur VRP est indisponible") from exc

    manager = pywrapcp.RoutingIndexManager(n, len(request.vehicles), ids.index(depot_id))
    routing = pywrapcp.RoutingModel(manager)

    def distance_callback(from_index, to_index):
        from_node = manager.IndexToNode(from_index)
        to_node = manager.IndexToNode(to_index)
        return int(dist[from_node][to_node] * 1000)  # mètres entiers

    transit_callback_index = routing.RegisterTransitCallback(distance_callback)
    routing.SetArcCostEvaluatorOfAllVehicles(transit_callback_index)

    # Capacités véhicule.
    capacities = [int(v.capacity or 0) for v in request.vehicles]
    has_capacity = any(c > 0 for c in capacities)
    if has_capacity:
        def demand_callback(from_index):
            node = manager.IndexToNode(from_index)
            return int(points[ids[node]].demand or 0)
        demand_callback_index = routing.RegisterUnaryTransitCallback(demand_callback)
        routing.AddDimensionWithVehicleCapacity(
            demand_callback_index, 0, capacities, True, "Capacity")

    # Fenêtres horaires (minutes depuis minuit).
    time_dim = None
    has_tw = any(p.time_window_start or p.time_window_end for p in request.points)
    if has_tw:
        def time_callback(from_index, to_index):
            from_node = manager.IndexToNode(from_index)
            to_node = manager.IndexToNode(to_index)
            return int(dist[from_node][to_node] / 40.0 * 60.0)
        time_callback_index = routing.RegisterTransitCallback(time_callback)
        routing.AddDimension(time_callback_index, 30 * 60, 30 * 60, False, "Time")
        time_dim = routing.GetDimensionOrDie("Time")
        for idx, pid in enumerate(ids):
            p = points[pid]
            ws = _to_minutes(p.time_window_start)
            we = _to_minutes(p.time_window_end)
            if ws is not None or we is not None:
                index = manager.NodeToIndex(idx)
                time_dim.CumulVar(index).SetRange(
                    ws if ws is not None else 0,
                    we if we is not None else 30 * 60)

    search_parameters = pywrapcp.DefaultRoutingSearchParameters()
    search_parameters.first_solution_strategy = (
        routing_enums_pb2.FirstSolutionStrategy.PATH_CHEAPEST_ARC)
    search_parameters.time_limit.seconds = 30

    solution = routing.SolveWithParameters(search_parameters)
    unfulfilled: list[str] = []
    if not solution:
        unfulfilled.append("Aucune solution réalisable trouvée (capacités ou fenêtres).")
        return VRPResponse(routes=[], unfulfilled_constraints=unfulfilled, meta=_meta())

    routes_out: list[VRPRoute] = []
    for v_idx, vehicle in enumerate(request.vehicles):
        start_index = routing.Start(v_idx)
        first = solution.Value(routing.NextVar(start_index))
        if routing.IsEnd(first):
            continue  # véhicule inutilisé
        index = start_index
        point_ids: list[str] = []
        legs: list[VRPLeg] = []
        total_dist = 0.0
        total_dur = 0.0
        total_demand = 0.0
        while not routing.IsEnd(index):
            node = manager.IndexToNode(index)
            pid = ids[node]
            point_ids.append(pid)
            total_demand += points[pid].demand or 0.0
            next_index = solution.Value(routing.NextVar(index))
            if not routing.IsEnd(next_index):
                next_node = manager.IndexToNode(next_index)
                d = dist[node][next_node]
                total_dist += d
                total_dur += d / 40.0 * 60.0
                legs.append(VRPLeg(
                    from_point_id=pid, to_point_id=ids[next_node],
                    distance_km=round(d, 3), duration_min=round(d / 40.0 * 60.0, 1)))
            index = next_index
        routes_out.append(VRPRoute(
            vehicle_id=vehicle.id,
            point_ids=point_ids,
            legs=legs,
            total_distance_km=round(total_dist, 3),
            total_duration_min=round(total_dur, 1),
            total_demand=round(total_demand, 2) if total_demand else None,
        ))

    total_cost_mad = round(sum(r.total_distance_km for r in routes_out) * 0.8, 2)
    return VRPResponse(
        routes=routes_out,
        total_cost_mad=total_cost_mad,
        unfulfilled_constraints=unfulfilled,
        solver="ortools",
        meta=_meta(),
    )


def _to_minutes(value: str | None) -> int | None:
    if not value:
        return None
    h, m = value.split(":")
    return int(h) * 60 + int(m)


def _meta() -> Meta:
    return Meta(source="ortools:9.x", generated_at=datetime.now(timezone.utc), simulated=False)
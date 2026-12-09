"""Tests VRP (OR-Tools) — skip si ortools absent."""

import pytest

ortools = pytest.importorskip("ortools.constraint_solver.pywrapcp")

from app.schemas import VRPPoint, VRPRequest, VRPVehicle  # noqa: E402
from app.services.vrp import solve_vrp  # noqa: E402


def _req(n_points=6, capacity=100):
    pts = [VRPPoint(id="depot", lat=33.6, lon=-7.6, demand=0)]
    for i in range(n_points - 1):
        pts.append(VRPPoint(id=f"p{i}", lat=33.6 + i * 0.01, lon=-7.6,
                            demand=10, time_window_start="08:00", time_window_end="18:00"))
    return VRPRequest(points=pts, vehicles=[VRPVehicle(id="v1", capacity=capacity)],
                      depot_point_id="depot")


def test_vrp_solution_realisable():
    res = solve_vrp(_req())
    assert res.solver == "ortools"
    assert res.routes, "au moins un véhicule utilisé"
    assert res.routes[0].point_ids
    assert res.meta.source.startswith("ortools")


def test_vrp_5_points_minimum():
    with pytest.raises(Exception):
        VRPRequest(points=[VRPPoint(id="a", lat=33.6, lon=-7.6)], vehicles=[VRPVehicle(id="v1")])


def test_vrp_20_points_maximum():
    pts = [VRPPoint(id=f"p{i}", lat=33.6 + i * 0.001, lon=-7.6) for i in range(21)]
    with pytest.raises(Exception):
        VRPRequest(points=pts, vehicles=[VRPVehicle(id="v1")])
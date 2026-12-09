"""Tests du score multi-critères J(r) et de la justification."""

from app.schemas import RouteCandidate, ScoreBreakdown, WeightsConfig
from app.services.scoring import _normalize, score_routes


def _route(rid, duration, cost, schools, unknown=0, risk="faible"):
    return RouteCandidate(
        route_id=rid,
        name=rid,
        distance_km=10.0,
        duration_min=duration,
        fuel_cost_mad=cost,
        schools_nearby=[],
        school_count=schools,
        school_risk=risk,
        traffic={"hour": 8, "factor": 0.5, "source": "simulation-horaire"},
        compatible=True,
        restriction_flags=[],
        unknown_restrictions=[{"restriction_type": "inconnue"}] * unknown,
        score=ScoreBreakdown(time_norm=0, cost_norm=0, risk_norm=0, school_norm=0,
                             J=0, weights=WeightsConfig()),
        justification=[],
    )


def test_normalisation_inversee():
    # Le plus petit (meilleur) obtient 0, le plus grand 1, interpolation lin.
    assert _normalize([10.0, 20.0, 30.0]) == [0.0, 0.5, 1.0]


def test_score_route_la_plus_rapide_et_moins_chere_gagne():
    a = _route("A", duration=100, cost=50, schools=0)
    b = _route("B", duration=200, cost=100, schools=5, risk="elevee")
    score_routes([a, b], WeightsConfig())
    assert a.score.J < b.score.J
    assert a.justification and b.justification
    # La justification mentionne le facteur dominant.
    assert "Facteur dominant" in a.justification[0]


def test_score_somme_des_poids():
    a = _route("A", duration=100, cost=50, schools=0)
    b = _route("B", duration=200, cost=100, schools=3)
    w = WeightsConfig()
    score_routes([a, b], w)
    for r in (a, b):
        s = r.score
        expected = (w.wt * s.time_norm + w.wc * s.cost_norm
                    + w.ws * s.risk_norm + w.we * s.school_norm)
        assert abs(s.J - expected) < 1e-6


def test_route_ecoles_vigilance_jamais_interdiction():
    a = _route("A", duration=100, cost=50, schools=4, risk="elevee")
    b = _route("B", duration=100, cost=50, schools=0)
    score_routes([a, b], WeightsConfig())
    # La route avec écoles n'est pas éliminée, juste pénalisée.
    assert a.compatible is True
    assert any("vigilance" in line for line in a.justification)
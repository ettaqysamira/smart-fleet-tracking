"""Score multi-critères explicable J(r) = wt·T + wc·C + ws·S + we·E.

Chaque critère est normalisé min-max sur l'ensemble des routes comparées
(plus bas = meilleur). Justification textuelle par route.
"""

from __future__ import annotations

from ..schemas import RouteCandidate, WeightsConfig


def _normalize(values: list[float]) -> list[float]:
    """Normalisation min-max : le meilleur (plus petit) obtient 0, le pire 1."""
    lo, hi = min(values), max(values)
    if hi - lo < 1e-9:
        return [0.0 for _ in values]
    return [(v - lo) / (hi - lo) for v in values]


def _risk_value(route: RouteCandidate) -> float:
    """Risque heuristique : restrictions inconnues (pénalité) + proximité écoles."""
    unknown_penalty = min(len(route.unknown_restrictions), 5) / 5.0
    school_penalty = {"faible": 0.0, "moyenne": 0.5, "elevee": 1.0}[route.school_risk]
    return 0.6 * unknown_penalty + 0.4 * school_penalty


def score_routes(routes: list[RouteCandidate], weights: WeightsConfig) -> None:
    """Calcule et applique le score J(r) + la justification sur chaque route (en place)."""
    if not routes:
        return
    t_norm = _normalize([r.duration_min for r in routes])
    c_norm = _normalize([r.fuel_cost_mad for r in routes])
    s_norm = _normalize([_risk_value(r) for r in routes])
    e_norm = _normalize([float(r.school_count) for r in routes])

    for i, route in enumerate(routes):
        J = (
            weights.wt * t_norm[i]
            + weights.wc * c_norm[i]
            + weights.ws * s_norm[i]
            + weights.we * e_norm[i]
        )
        route.score = _build_score(t_norm[i], c_norm[i], s_norm[i], e_norm[i], J, weights)
        route.justification = _justify(route, t_norm[i], c_norm[i], s_norm[i], e_norm[i], weights)


def _build_score(t, c, s, e, J, weights):
    from ..schemas import ScoreBreakdown

    return ScoreBreakdown(
        time_norm=round(t, 4), cost_norm=round(c, 4),
        risk_norm=round(s, 4), school_norm=round(e, 4),
        J=round(J, 4), weights=weights,
    )


def _justify(route: RouteCandidate, t, c, s, e, weights: WeightsConfig) -> list[str]:
    """Justification textuelle : facteurs dominants + alertes explicites."""
    parts: list[str] = []
    factors = [
        ("temps", t, weights.wt),
        ("coût carburant", c, weights.wc),
        ("risque", s, weights.ws),
        ("écoles", e, weights.we),
    ]
    dominant = max(factors, key=lambda f: f[1] * f[2])
    parts.append(
        f"Facteur dominant : {dominant[0]} (contribution {dominant[1] * dominant[2]:.2f})."
    )
    if route.school_count:
        if route.schools_nearby:
            nearest = min(sc.distance_m for sc in route.schools_nearby)
            parts.append(
                f"{route.school_count} école(s) à moins de {int(nearest)} m : vigilance accrue "
                f"(facteur de vigilance, pas une interdiction)."
            )
        else:
            parts.append(
                f"{route.school_count} école(s) signalée(s) : vigilance accrue "
                f"(facteur de vigilance, pas une interdiction)."
            )
    if route.unknown_restrictions:
        parts.append(
            f"{len(route.unknown_restrictions)} restriction(s) inconnue(s) sur le tracé : "
            f"à vérifier manuellement — jamais déclarée sûre."
        )
    if not route.compatible:
        parts.append("Route éliminée : gabarit incompatible (contrainte dure).")
    parts.append(
        f"Score J = {weights.wt}·T + {weights.wc}·C + {weights.ws}·S + {weights.we}·E = "
        f"{route.score.J if route.score else 'n/a'}."
    )
    return parts
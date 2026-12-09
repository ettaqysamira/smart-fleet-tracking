"""Accès PostGIS (schéma gis) : écoles à proximité et restrictions sur le tracé.

Toute indisponibilité de la base est remontée proprement (available=False) :
une donnée absente n'est jamais déclarée « sûre ».
"""

from __future__ import annotations

import re
from datetime import datetime, timezone

from ..config import settings
from ..schemas import PointLatLon, RestrictionFlag, SchoolNearby, TruckProfile

_NUMBER = re.compile(r"-?\d+(?:[.,]\d+)?")


def _parse_number(value: str | None) -> float | None:
    """Extrait la première valeur numérique d'un texte OSM (« 4.0 m », « 40 t »...)."""
    if value is None:
        return None
    match = _NUMBER.search(value)
    if not match:
        return None
    try:
        return float(match.group(0).replace(",", "."))
    except ValueError:
        return None


def _wkt_linestring(points: list[tuple[float, float]]) -> str | None:
    """Construit un WKT LINESTRING (lon lat) à partir de (lat, lon)."""
    if len(points) < 2:
        return None
    coords = ", ".join(f"{lon} {lat}" for lat, lon in points)
    return f"LINESTRING({coords})"


class GeoRepository:
    """Requêtes PostGIS sur le référentiel partagé (gis.schools, gis.restrictions)."""

    def __init__(self) -> None:
        self._available: bool | None = None

    # -- connexion paresseuse -------------------------------------------------
    def _connect(self):
        import psycopg  # import paresseux : le service démarre sans la base

        return psycopg.connect(
            host=settings.postgres_host,
            port=settings.postgres_port,
            dbname=settings.postgres_db,
            user=settings.postgres_user,
            password=settings.postgres_password,
            connect_timeout=3,
        )

    @property
    def available(self) -> bool:
        if self._available is None:
            try:
                with self._connect() as conn:
                    with conn.cursor() as cur:
                        cur.execute("SELECT 1")
                self._available = True
            except Exception:
                self._available = False
        return self._available

    # -- écoles ---------------------------------------------------------------
    def schools_nearby(
        self, points: list[tuple[float, float]], radius_m: int
    ) -> tuple[list[SchoolNearby], bool]:
        """Écoles à moins de `radius_m` du tracé. Renvoie (liste, base_disponible)."""
        wkt = _wkt_linestring(points)
        if wkt is None or not self.available:
            return [], self.available
        try:
            with self._connect() as conn:
                with conn.cursor() as cur:
                    cur.execute(
                        """
                        SELECT COALESCE(s.name, 'Ecole ' || s.id::text) AS name,
                               ST_Distance(s.geom::geography, r.geom::geography) AS dist_m
                        FROM gis.schools s
                        CROSS JOIN ST_GeomFromText(%s, 4326) r
                        WHERE ST_DWithin(s.geom::geography, r.geom::geography, %s)
                        ORDER BY dist_m
                        LIMIT 50
                        """,
                        (wkt, radius_m),
                    )
                    rows = cur.fetchall()
            return [SchoolNearby(name=row[0], distance_m=round(float(row[1]), 1)) for row in rows], True
        except Exception:
            return [], False

    # -- restrictions ---------------------------------------------------------
    def restrictions_on_route(
        self, points: list[tuple[float, float]], truck: TruckProfile
    ) -> tuple[list[RestrictionFlag], list[RestrictionFlag]]:
        """Restrictions intersectant le tracé.

        Renvoie (flags_bloquants, restrictions_inconnues). Une restriction dont les
        champs pertinents sont absents est signalée comme inconnue — jamais sûre.
        """
        wkt = _wkt_linestring(points)
        if wkt is None or not self.available:
            return [], []
        flags: list[RestrictionFlag] = []
        unknown: list[RestrictionFlag] = []
        try:
            with self._connect() as conn:
                with conn.cursor() as cur:
                    cur.execute(
                        """
                        SELECT maxheight, maxweight, maxwidth, hgv, source, extracted_at
                        FROM gis.restrictions
                        WHERE ST_Intersects(geom, ST_GeomFromText(%s, 4326))
                        """,
                        (wkt,),
                    )
                    rows = cur.fetchall()
                    cur.execute(
                        """
                        SELECT kind, value, source, verified_at
                        FROM gis.restrictions_manual
                        WHERE ST_Intersects(geom, ST_GeomFromText(%s, 4326))
                        """,
                        (wkt,),
                    )
                    manual_rows = cur.fetchall()
        except Exception:
            return [], []

        for maxheight, maxweight, maxwidth, hgv, source, extracted_at in rows:
            fresh = extracted_at.isoformat() if extracted_at else None
            decisive = False
            if maxheight is not None:
                limit = _parse_number(maxheight)
                if limit is not None and limit < truck.height_m:
                    flags.append(RestrictionFlag(
                        restriction_type="hauteur", blocked=True,
                        value_on_route=maxheight, limit_value=limit,
                        source=source or "osm", freshness=fresh))
                    decisive = True
            if maxweight is not None:
                limit = _parse_number(maxweight)
                if limit is not None and limit < truck.weight_t:
                    flags.append(RestrictionFlag(
                        restriction_type="poids", blocked=True,
                        value_on_route=maxweight, limit_value=limit,
                        source=source or "osm", freshness=fresh))
                    decisive = True
            if maxwidth is not None:
                limit = _parse_number(maxwidth)
                if limit is not None and limit < truck.width_m:
                    flags.append(RestrictionFlag(
                        restriction_type="largeur", blocked=True,
                        value_on_route=maxwidth, limit_value=limit,
                        source=source or "osm", freshness=fresh))
                    decisive = True
            if hgv is not None and hgv.strip().lower() in {"no", "false", "0", "none"}:
                flags.append(RestrictionFlag(
                    restriction_type="bloquante", blocked=True,
                    value_on_route=hgv, limit_value=None,
                    source=source or "osm", freshness=fresh))
                decisive = True
            if not decisive and (maxheight is None and maxweight is None and maxwidth is None):
                unknown.append(RestrictionFlag(
                    restriction_type="inconnue", blocked=False,
                    value_on_route=None, limit_value=None,
                    source=source or "osm", freshness=fresh))

        for kind, value, source, verified_at in manual_rows:
            fresh = verified_at.isoformat() if verified_at else None
            limit = _parse_number(value)
            kind_l = (kind or "").lower()
            if limit is None:
                unknown.append(RestrictionFlag(
                    restriction_type="inconnue", blocked=False, value_on_route=value,
                    limit_value=None, source=source or "manuel", freshness=fresh))
                continue
            if "height" in kind_l or "hauteur" in kind_l:
                if limit < truck.height_m:
                    flags.append(RestrictionFlag(
                        restriction_type="hauteur", blocked=True, value_on_route=value,
                        limit_value=limit, source=source or "manuel", freshness=fresh))
            elif "weight" in kind_l or "poids" in kind_l:
                if limit < truck.weight_t:
                    flags.append(RestrictionFlag(
                        restriction_type="poids", blocked=True, value_on_route=value,
                        limit_value=limit, source=source or "manuel", freshness=fresh))
            elif "width" in kind_l or "largeur" in kind_l:
                if limit < truck.width_m:
                    flags.append(RestrictionFlag(
                        restriction_type="largeur", blocked=True, value_on_route=value,
                        limit_value=limit, source=source or "manuel", freshness=fresh))
            else:
                unknown.append(RestrictionFlag(
                    restriction_type="inconnue", blocked=False, value_on_route=value,
                    limit_value=limit, source=source or "manuel", freshness=fresh))
        return flags, unknown
#!/usr/bin/env python3
# Stream un fichier GeoJSONSeq (une feature par ligne) et genere un script SQL qui charge
# les geometries par lots (COPY + INSERT) sans jamais charger le fichier en memoire.
# Usage: cat schools.geojsonseq | python3 load_geojsonseq.py --mode schools > load.sql
import argparse
import os
import sys

BATCH = int(os.environ.get("DATA_LOAD_BATCH", "5000"))

INSERT_SQL = {
    "schools": """
INSERT INTO gis.schools (osm_id, osm_type, name, category, sensitive_zone, geom, extracted_at)
SELECT j->'properties'->>'@id',
       j->'properties'->>'@type',
       NULLIF(j->'properties'->>'name',''),
       COALESCE(j->'properties'->>'amenity', j->'properties'->>'building'),
       (j->'properties'->>'amenity') IN ('school','kindergarten','college','university'),
       ST_SetSRID(ST_GeomFromGeoJSON((j->'geometry')::text), 4326),
       now()
FROM (SELECT json::jsonb AS j FROM gis.stg) s
WHERE (j->'geometry') IS NOT NULL;
""",
    "restrictions": """
INSERT INTO gis.restrictions (osm_id, osm_type, highway, maxheight, maxweight, maxwidth, hgv, tags, geom, source, extracted_at)
SELECT j->'properties'->>'@id',
       j->'properties'->>'@type',
       j->'properties'->>'highway',
       j->'properties'->>'maxheight',
       j->'properties'->>'maxweight',
       j->'properties'->>'maxwidth',
       j->'properties'->>'hgv',
       j->'properties'::jsonb,
       'osm',
       now()
FROM (SELECT json::jsonb AS j FROM gis.stg) s
WHERE (j->'geometry') IS NOT NULL;
""",
}

def emit_block(lines, mode):
    print("COPY gis.stg(json) FROM stdin;")
    for line in lines:
        sys.stdout.write(line.rstrip("\n") + "\n")
    print("\\.")
    print(INSERT_SQL[mode])
    print("TRUNCATE gis.stg;")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", required=True)
    ap.add_argument("--mode", choices=["schools", "restrictions"], required=True)
    args = ap.parse_args()

    print("TRUNCATE gis.schools;" if args.mode == "schools" else "TRUNCATE gis.restrictions;")
    lines = []
    with open(args.input, encoding="utf-8") as fh:
        for line in fh:
            if not line.strip():
                continue
            lines.append(line)
            if len(lines) >= BATCH:
                emit_block(lines, args.mode)
                lines = []
    if lines:
        emit_block(lines, args.mode)


if __name__ == "__main__":
    main()
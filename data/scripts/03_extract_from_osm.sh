#!/usr/bin/env bash
# 03 - Extrait les POI scolaires et les restrictions routieres du PBF actif
#      avec osmium (sans decoupage spatial supplementaire), puis exporte en
#      GeoJSONSeq pour chargement par lots dans PostGIS.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"

PBFXML="$(region_pbf)"
require_region_pbf

mkdir -p "$EXTRACT_DIR"
IMAGE="${OSMIUM_IMAGE:-osmcode/osmium-tool:latest}"

# --- Ecoles / zones sensibles (n/w/r avec amenity scolaire) ---
log "Extraction ecoles/zones sensibles ..."
docker run --rm \
  -v "$(cd "$BASE_DIR/data/out" && pwd)":/data \
  "$IMAGE" \
  osmium tags-filter "$PBFXML" \
    nwr/amenity=school nwr/amenity=kindergarten nwr/amenity=college nwr/amenity=university \
    -o "$EXTRACT_DIR/schools.osm.pbf"
docker run --rm \
  -v "$(cd "$BASE_DIR/data/out" && pwd)":/data \
  "$IMAGE" \
  osmium export "$EXTRACT_DIR/schools.osm.pbf" -o "$EXTRACT_DIR/schools.geojsonseq"

# --- Restrictions routieres camion (maxheight, maxweight, maxwidth, hgv=no) ---
log "Extraction restrictions camion ..."
docker run --rm \
  -v "$(cd "$BASE_DIR/data/out" && pwd)":/data \
  "$IMAGE" \
  osmium tags-filter "$PBFXML" \
    w/maxheight w/maxweight w/maxwidth w/hgv=no \
    -o "$EXTRACT_DIR/restrictions.osm.pbf"
docker run --rm \
  -v "$(cd "$BASE_DIR/data/out" && pwd)":/data \
  "$IMAGE" \
  osmium export "$EXTRACT_DIR/restrictions.osm.pbf" -o "$EXTRACT_DIR/restrictions.geojsonseq"

log "OK: $EXTRACT_DIR/schools.geojsonseq et $EXTRACT_DIR/restrictions.geojsonseq"
ls -lh "$EXTRACT_DIR"/*.geojsonseq
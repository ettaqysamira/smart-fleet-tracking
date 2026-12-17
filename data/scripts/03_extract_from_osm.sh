#!/usr/bin/env bash
# 03 - Extrait les POI scolaires et les restrictions routieres du PBF actif
#      avec osmium (sans decoupage spatial supplementaire), puis exporte en
#      GeoJSONSeq pour chargement par lots dans PostGIS.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"

PBFXML="$(region_pbf)"
require_region_pbf
PBF_CONTAINER="$(container_data_path "$PBFXML")"

mkdir -p "$EXTRACT_DIR"
IMAGE="${OSMIUM_IMAGE:-iboates/osmium:1.19.0}"

# --- Ecoles / zones sensibles (n/w/r avec amenity scolaire) ---
log "Extraction ecoles/zones sensibles ..."
MSYS_NO_PATHCONV=1 docker run --rm \
  --mount "type=bind,source=$DATA_OUT_MOUNT,target=/data" \
  "$IMAGE" \
  tags-filter "$PBF_CONTAINER" \
    nwr/amenity=school nwr/amenity=kindergarten nwr/amenity=college nwr/amenity=university \
    -o "$EXTRACT_DIR/schools.osm.pbf"
MSYS_NO_PATHCONV=1 docker run --rm \
  --mount "type=bind,source=$DATA_OUT_MOUNT,target=/data" \
  "$IMAGE" \
  export /data/extract/schools.osm.pbf -o /data/extract/schools.geojsonseq

# --- Restrictions routieres camion (maxheight, maxweight, maxwidth, hgv=no) ---
log "Extraction restrictions camion ..."
MSYS_NO_PATHCONV=1 docker run --rm \
  --mount "type=bind,source=$DATA_OUT_MOUNT,target=/data" \
  "$IMAGE" \
  tags-filter "$PBF_CONTAINER" \
    w/maxheight w/maxweight w/maxwidth w/hgv=no \
    -o "$EXTRACT_DIR/restrictions.osm.pbf"
MSYS_NO_PATHCONV=1 docker run --rm \
  --mount "type=bind,source=$DATA_OUT_MOUNT,target=/data" \
  "$IMAGE" \
  export /data/extract/restrictions.osm.pbf -o /data/extract/restrictions.geojsonseq

log "OK: $EXTRACT_DIR/schools.geojsonseq et $EXTRACT_DIR/restrictions.geojsonseq"
ls -lh "$EXTRACT_DIR"/*.geojsonseq

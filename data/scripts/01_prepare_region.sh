#!/usr/bin/env bash
# 01 - Prepare la region OSM : telecharge l'extrait Geofabrik (Maroc) et,
# si REGION=casablanca, decoupe avec osmium sur la bbox de la region.
# Usage: bash data/scripts/01_prepare_region.sh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=common.sh
source "$SCRIPT_DIR/common.sh"

if ! command -v curl >/dev/null 2>&1; then
  echo "ERREUR: curl requis." >&2; exit 1
fi

RAW="$RAW_DIR/morocco-latest.osm.pbf"
URL="https://download.geofabrik.de/africa/morocco/morocco-latest.osm.pbf"

mkdir -p "$RAW_DIR" "$REGION_DIR"

if [ ! -f "$RAW" ]; then
  log "Telechargement de l'extrait Maroc (Geofabrik, ~234 Mo)..."
  curl -L --fail --retry 3 --retry-delay 5 -o "$RAW" "$URL"
fi
log "PBF brut pret: $RAW ($(du -h "$RAW" | cut -f1))"

if [ "${REGION:-morocco}" = "casablanca" ]; then
  PBF="$REGION_DIR/casablanca.osm.pbf"
  if [ ! -f "$PBF" ]; then
    log "Decoupage bbox Casablanca via osmium..."
    mkdir -p "$REGION_DIR"
    read -r BBOX_WEST BBOX_SOUTH BBOX_EAST BBOX_NORTH <<< "$BBOX_CASABLANCA"
    MSYS_NO_PATHCONV=1 docker run --rm \
      --mount "type=bind,source=$DATA_OUT_MOUNT,target=/data" \
      "${OSMIUM_IMAGE:-iboates/osmium:1.19.0}" \
      extract --bbox "$BBOX_WEST,$BBOX_SOUTH,$BBOX_EAST,$BBOX_NORTH" -o /data/region/casablanca.osm.pbf /data/raw/morocco-latest.osm.pbf
  fi
  log "PBF region prêt: $PBF"
else
  log "Region '$REGION' : PBF brut seul (aucun decoupage)."
fi

log "OK: region=${REGION} pbf=$(region_pbf)"

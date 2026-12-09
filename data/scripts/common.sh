# Common helpers for the Smart Fleet data pipeline (Étapes 2+).
# Sources the project .env (or .env.example) and exposes:
#   REGION, BBOX_CASABLANCA, VALHALLA_IMAGE, VALHALLA_PORT, DATA_LOAD_BATCH
set -euo pipefail

BASE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
PROJECT_ROOT="$(pwd)"

# Prefer the real .env; fall back to .env.example.
if [ -f ".env" ]; then
  set -a; . ./.env; set +a
else
  set -a; . ./.env.example; set +a
fi

: "${REGION:=morocco}"
OUT_DIR="$BASE_DIR/data/out"
RAW_DIR="$OUT_DIR/raw"
EXTRACT_DIR="$OUT_DIR/extract"
REGION_DIR="$OUT_DIR/region"
TILES_DIR="$OUT_DIR/tiles"

BBOX_CASABLANCA="${BBOX_CASABLANCA:--7.72 33.48 -7.50 33.68}"

export BASE_DIR OUT_DIR RAW_DIR EXTRACT_DIR REGION_DIR TILES_DIR BBOX_CASABLANCA REGION

log() { echo "==> $*"; }

# Chemin du PBF source pour la region active.
region_pbf() {
  if [ "$REGION" = "casablanca" ]; then
    echo "$REGION_DIR/casablanca.osm.pbf"
  else
    echo "$RAW_DIR/morocco-latest.osm.pbf"
  fi
}

# Vérifie que le PBF existe, sinon appelle 01.
require_region_pbf() {
  local pbf
  pbf="$(region_pbf)"
  if [ ! -f "$pbf" ]; then
    echo "ERREUR: PBF source absent : $pbf" >&2
    echo "Lancer d'abord: bash data/scripts/01_prepare_region.sh" >&2
    exit 1
  fi
}

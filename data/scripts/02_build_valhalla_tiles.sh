#!/usr/bin/env bash
# 02 - Construit les tuiles Valhalla pour la region active (REGION depuis .env).
# Image: valhalla/valhalla (image officielle, cf. docs/data.md)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"

PBFXML="$(region_pbf)"
require_region_pbf

mkdir -p "$TILES_DIR"

IMAGE="${VALHALLA_IMAGE:-valhalla/valhalla:latest}"
CONCURRENCY="${VALHALLA_CONCURRENCY:-4}"

log "Image Valhalla: $IMAGE"
log "Source PBF: $PBFXML"
log "Tuiles: $TILES_DIR"
log "Concurrence: $CONCURRENCY"

# 1) Generation d'une config valide via valhalla_build_config (recommande par Valhalla).
#    -> ecrit /data/out/valhalla.json (tile_dir=/data/tiles)
docker run --rm \
  -v "$(cd "$BASE_DIR/data/out" && pwd)":/data \
  "$IMAGE" \
  valhalla_build_config \
    --mjolnir-tile-dir /data/tiles \
    --mjolnir-concurrency "$CONCURRENCY" \
    > "$OUT_DIR/valhalla.json"
log "Config generee: $OUT_DIR/valhalla.json"

# 2) Construction des tuiles (commande officielle Valhalla).
#    Pour le Maroc entier: comptez ~5-20 min, 6-12 Go RAM temporaires,
#    et plusieurs Go de disque pour les tuiles (voir docs/data.md).
docker run --rm \
  -v "$(cd "$BASE_DIR/data/out" && pwd)":/data \
  "$IMAGE" \
  valhalla_build_tiles -c /data/valhalla.json "$PBFXML"

log "Tuiles construites dans $TILES_DIR"
log "Fin: lancer 'make data-up' pour demarrer le service Valhalla (port ${VALHALLA_PORT:-8002})."
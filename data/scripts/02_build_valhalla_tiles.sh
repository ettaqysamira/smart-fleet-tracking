#!/usr/bin/env bash
# 02 - Construit les tuiles Valhalla pour la region active (REGION depuis .env).
# Image: valhalla/valhalla (image officielle, cf. docs/data.md)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"

PBFXML="$(region_pbf)"
require_region_pbf
PBF_RELATIVE="${PBFXML#"$OUT_DIR"/}"
PBF_BUILD_PATH="/host/$PBF_RELATIVE"

mkdir -p "$TILES_DIR"

IMAGE="${VALHALLA_IMAGE:-ghcr.io/valhalla/valhalla:latest}"
CONCURRENCY="${VALHALLA_CONCURRENCY:-4}"
DATA_VOLUME="${VALHALLA_DATA_VOLUME:-smartfleet-valhalla-data}"
docker volume create "$DATA_VOLUME" >/dev/null

log "Image Valhalla: $IMAGE"
log "Source PBF: $PBFXML"
log "Volume des tuiles: $DATA_VOLUME:/data/tiles"
log "Concurrence: $CONCURRENCY"

# 1) Génère la configuration dans un volume Docker natif afin d'éviter les écritures
#    lentes sur le disque Windows partagé.
MSYS_NO_PATHCONV=1 docker run --rm \
  --mount "type=volume,source=$DATA_VOLUME,target=/data" \
  "$IMAGE" sh -c \
    "valhalla_build_config --mjolnir-tile-dir /data/tiles --mjolnir-concurrency $CONCURRENCY > /data/valhalla.json"
log "Configuration générée dans le volume $DATA_VOLUME"

# 2) Construction des tuiles (commande officielle Valhalla).
#    Pour le Maroc entier: comptez ~5-20 min, 6-12 Go RAM temporaires,
#    et plusieurs Go de disque pour les tuiles (voir docs/data.md).
MSYS_NO_PATHCONV=1 docker run --rm \
  --mount "type=volume,source=$DATA_VOLUME,target=/data" \
  --mount "type=bind,source=$DATA_OUT_MOUNT,target=/host,readonly" \
  "$IMAGE" \
  valhalla_build_tiles -c /data/valhalla.json "$PBF_BUILD_PATH"

log "Tuiles construites dans le volume $DATA_VOLUME"
log "Fin: lancer 'make data-up' pour demarrer le service Valhalla (port ${VALHALLA_PORT:-8002})."

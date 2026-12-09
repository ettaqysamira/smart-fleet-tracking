#!/usr/bin/env bash
# 04 - Charge les fichiers GeoJSONSeq dans PostGIS (schema gis), par lots.
# Utilise psql DANS le conteneur postgres (aucune installation psql requise sur l'hote).
# Precondition: postgres demarre (make up).
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"

PSQL() {
  docker compose -f "$BASE_DIR/infra/docker-compose.yml" exec -T postgres \
    psql -U "${POSTGRES_USER:-smartfleet}" -d "${POSTGRES_DB:-smartfleet}" -v ON_ERROR_STOP=1 "$@"
}

mkdir -p "$OUT_DIR/load"

log "Creation du schema gis ..."
PSQL < "$SCRIPT_DIR/../sql/10_schema.sql" >/dev/null

for mode in schools restrictions; do
  log "Preparation du chargement $mode (par lots) ..."
  python3 "$SCRIPT_DIR/load_geojsonseq.py" \
    --input "$EXTRACT_DIR/$mode.geojsonseq" \
    --mode "$mode" > "$OUT_DIR/load/$mode.sql"
  log "Chargement $mode dans PostGIS ..."
  PSQL < "$OUT_DIR/load/$mode.sql" >/dev/null
  log "$mode charge."
done

log "OK: donnees geografiques chargees dans le schema gis."
#!/usr/bin/env bash
# Orchestre l'etape 2 : 01 region -> 02 tuiles -> 03 extractions -> data-up
# -> 04 import -> 05 rapport -> 06 routes.
set -euo pipefail

DATA_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$DATA_DIR/.."   # racine du depot

bash data/scripts/01_prepare_region.sh
bash data/scripts/02_build_valhalla_tiles.sh
bash data/scripts/03_extract_from_osm.sh

make data-up

bash data/scripts/04_load_postgis.sh
bash data/scripts/05_coverage_report.sh
bash data/scripts/06_test_routes.sh

echo "ETAPE 2 terminee."
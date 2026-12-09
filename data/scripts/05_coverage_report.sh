#!/usr/bin/env bash
# 05 - Rapport de couverture : nombre d'ecoles et de restrictions camion
# pour toute la region chargee ET pour Casablanca (bbox) separément.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"

PSQL() {
  docker compose -f "$BASE_DIR/infra/docker-compose.yml" exec -T postgres \
    psql -U "${POSTGRES_USER:-smartfleet}" -d "${POSTGRES_DB:-smartfleet}" -v ON_ERROR_STOP=1 "$@"
}

BBOX="${BBOX_CASABLANCA:--7.72 33.48 -7.50 33.68}"
set -- $BBOX
LON_MIN=$1; LAT_MIN=$2; LON_MAX=$3; LAT_MAX=$4

log "Couverture: region='${REGION}' | bbox Casablanca=($BBOX)"
echo

PSQL <<SQL
SELECT 'TOTAL region' AS zone, count(*) AS ecoles FROM gis.schools
UNION ALL
SELECT 'Casablanca',   count(*) FROM gis.schools
 WHERE ST_Intersects(geom, ST_MakeEnvelope($LON_MIN,$LAT_MIN,$LON_MAX,$LAT_MAX,4326));

SELECT 'TOTAL region' AS zone, count(*) AS restrictions_camion FROM gis.restrictions
UNION ALL
SELECT 'Casablanca',   count(*) FROM gis.restrictions
 WHERE ST_Intersects(geom, ST_MakeEnvelope($LON_MIN,$LAT_MIN,$LON_MAX,$LAT_MAX,4326));

SELECT 'Detail Casablanca' AS info;
SELECT COALESCE(maxheight,'')||COALESCE(maxweight,'')||COALESCE(maxwidth,'') AS tags,
       COALESCE(hgv,'') AS hgv, count(*) AS nb
FROM gis.restrictions
WHERE ST_Intersects(geom, ST_MakeEnvelope($LON_MIN,$LAT_MIN,$LON_MAX,$LAT_MAX,4326))
GROUP BY tags,hgv ORDER BY nb DESC;

SELECT 'Restrictions manuelles (source=manuel)' AS info, count(*) FROM gis.restrictions_manual;
SQL

echo
echo "Note honnete: ce rapport compte les elements OSM presents. Une absence d'element ne signifie pas une absence de restriction sur le terrain."
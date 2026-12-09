#!/usr/bin/env bash
# 06 - Tests de routage camion via Valhalla (profil 'truck').
# 1) Derb Omar -> EMSI Roudani (cas directeur Casablanca)
# 2) Casablanca -> Tanger Med (longue distance)
# 3) Casablanca -> Marrakech (longue distance)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"

PORT="${VALHALLA_PORT:-8002}"
BASE="http://localhost:${PORT}"
POINTS="$BASE_DIR/data/config/points.json"

route() {
  local name="$1" from="$2" to="$3"
  echo "--- $name"
  local body
  body=$(python3 - "$POINTS" "$from" "$to" <<'PY'
import json, sys
p = json.load(open(sys.argv[1]))
a, b = p[sys.argv[2]], p[sys.argv[3]]
print(json.dumps({
    "locations": [{"lat": a["lat"], "lon": a["lon"]}, {"lat": b["lat"], "lon": b["lon"]}],
    "costing": "truck",
    "units": "kilometers",
}))
PY
)
  curl -s -X POST "$BASE/route" -H 'Content-Type: application/json' -d "$body" | python3 -c '
import json, sys
try:
    d = json.load(sys.stdin)
    t = d.get("trip", {})
    if d.get("status") == 0 and t.get("status") == 0:
        print("  statut: OK  distance: %.1f km  duree: %.1f min" % (
            t["length"] / 1000.0, t["summary"]["time"] / 60.0))
    else:
        print("  statut: ERREUR  message:", d.get("message") or d.get("error"))
except Exception as e:
    print("  statut: ERREUR reponse:", e)
'
}

route "Derb Omar -> EMSI Roudani"  derb_omar  emsi_roudani
route "Casablanca -> Tanger Med"   derb_omar  tanger_med
route "Casablanca -> Marrakech"    derb_omar  marrakech

echo
echo "Termine. Les coordonnees utilisees sont des approximations (voir data/config/points.json)."
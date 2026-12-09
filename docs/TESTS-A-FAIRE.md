# Tests à faire — Smart Fleet

> Toutes les étapes ont été écrites sans machine Docker dans l'environnement de l'agent.
> Les tests unitaires/Testcontainers sont fournis mais **non exécutés** dans l'environnement de l'agent.
> À lancer à la fin, dans l'ordre indiqué.

---

## Étape 1 — Socle (services Java + infra)

### 1.1 Préparer
```bash
cp .env.example .env
make up
```
**Attendu** : conteneurs `smartfleet-postgres`, `-rabbitmq`, `-minio`, `-discovery`, `-config-server`, `-api-gateway` démarrés (voir `make ps`).

### 1.2 Vérifier Eureka
```bash
curl -s http://localhost:8761/eureka/apps
```
**Attendu** : JSON listant au moins `API-GATEWAY` et `CONFIG-SERVER`.

### 1.3 Vérifier les healthchecks
```bash
curl -s http://localhost:8761/actuator/health
curl -s http://localhost:8888/actuator/health
curl -s http://localhost:8080/actuator/health
```
**Attendu** : `{"status":"UP"}` pour chacun.

---

## Étape 2 — Données géographiques

### 2.1 Région + tuiles + service Valhalla
```bash
make data-region
make data-tiles
make data-up
```
**Attendu** : `data/out/valhalla.json` + `data/out/tiles/` créés ; conteneur `smartfleet-valhalla` UP ; `curl http://localhost:8002/status` répond `{}`.

### 2.2 Extraction + import PostGIS
```bash
make data-extract
make data-import
```
**Attendu** : `data/out/extract/schools.geojsonseq` et `restrictions.geojsonseq` existent ; tables `gis.schools` et `gis.restrictions` peuplées (aucune erreur psql).

### 2.3 Couverture et routage
```bash
make data-report
make data-route
```
**Attendu** : tableau écoles/restrictions (total région + Casablanca) ; 3 lignes "statut: OK" avec distance et durée (Derb Omar→EMSI Roudani, Casablanca→Tanger Med, Casablanca→Marrakech).

---

## Étape 3a — auth-service

### 3.1 Démarrer
```bash
make up
```
**Attendu** : conteneur `smartfleet-auth-service` UP (port 8081), Flyway applique `V1__init_auth.sql` et `V2__demo_data.sql`.

### 3.2 Connexion admin (entreprise 1)
```bash
curl -s -X POST http://localhost:8081/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@acme.ma","password":"password"}'
```
**Attendu** : `200` avec `accessToken`, `refreshToken`, `tokenType`=`Bearer`, `role`=ADMIN, `companyId` renseigné.

Décoder le JWT (partie centrale base64) : doit contenir `companyId`, `role`, `sub`.

### 3.3 Connexion conducteur (entreprise 2)
```bash
curl -s -X POST http://localhost:8081/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"driver1@globex.ma","password":"password"}'
```
**Attendu** : `200`, `role`=DRIVER, `companyId` = celui de l'entreprise 2 (≠ entreprise 1).

### 3.4 Mauvais mot de passe
```bash
curl -s -o /dev/null -w "%{http_code}" -X POST http://localhost:8081/api/v1/auth/login \
  -H "Content-Type: application/json" -d '{"email":"admin@acme.ma","password":"faux"}'
```
**Attendu** : `401`.

### 3.5 Rafraîchir
```bash
curl -s -X POST http://localhost:8081/api/v1/auth/refresh \
  -H "Content-Type: application/json" -d '{"refreshToken":"<COLLER_LE_REFRESH>"}'
```
**Attendu** : `200` avec un nouveau `accessToken`.

### 3.6 Lister les utilisateurs (ADMIN, scoping entreprise)
```bash
TOKEN="<accessToken admin acme>"
curl -s http://localhost:8081/api/v1/users -H "Authorization: Bearer $TOKEN"
```
**Attendu** : uniquement les utilisateurs de l'entreprise acme (isolation inter-entreprises).

### 3.7 Tests automatisés (auth-service)
```bash
cd services && mvn -pl auth-service test
```
**Attendu** : `JwtServiceTest`, `AuthServiceTest` verts ; `AuthFlowIT` (Testcontainers, PostgreSQL) s'exécute si Docker est disponible.

### 3.8 OpenAPI
```bash
curl -s http://localhost:8081/v3/api-docs | head -c 200
```
**Attendu** : document OpenAPI JSON.

---

## Étape 3b — Sécurité et Gateway

La Gateway (`http://localhost:8080`) est le point d'entrée unique ; auth-service (8081) et fleet-service (8082) n'exposent plus de port et ne sont joignables que via le réseau Docker (sauf profil `dev-direct`).

### 3.1 Démarrer
```bash
make up
```
**Attendu** : `smartfleet-api-gateway`, `smartfleet-auth-service`, `smartfleet-fleet-service` UP.

### 3.2 Connexion via la Gateway (RFC: le client ne voit pas les services en direct)
```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@acme.ma","password":"password"}'
```
**Attendu** : `200` avec `accessToken` (décoder le JWT : `companyId`, `role`=ADMIN, `sub`).

### 3.3 Réinitialisation du mot de passe via la Gateway
```bash
curl -s -o /dev/null -w "%{http_code}" -X POST http://localhost:8080/api/v1/auth/forgot-password \
  -H "Content-Type: application/json" -d '{"companyId":1,"email":"admin@acme.ma"}'
```
**Attendu** : `200` (même si le compte n'existe pas : pas de révélation de compte).  
Le jeton brut est journalisé par auth-service (démo : consulter les logs) et stocké haché.

```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/auth/reset-password \
  -H "Content-Type: application/json" \
  -d '{"token":"<JETON_BRUT>","newPassword":"nouveau_mdp_123"}'
```
**Attendu** : `204`, puis login avec `nouveau_mdp_123` en `200` et l'ancien mot de passe rejeté en `401`.  
Le même jeton réutilisé → `400` ; jeton expiré → `400`.

### 3.4 Fleet via la Gateway avec JWT
```bash
TOKEN="$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" -d '{"email":"admin@acme.ma","password":"password"}' \
  | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')"
curl -s -w "\n%{http_code}" http://localhost:8080/api/v1/fleet/vehicles \
  -H "Authorization: Bearer $TOKEN"
```
**Attendu** : `200` avec les véhicules de l'entreprise 1 (isolation inter-entreprises).

### 3.5 En-tête X-Company-Id falsifié est ignoré par la Gateway
```bash
curl -s -w "\n%{http_code}" http://localhost:8080/api/v1/fleet/vehicles \
  -H "Authorization: Bearer $TOKEN" \
  -H "X-Company-Id: 999"
```
**Attendu** : `200` avec tableau vide — la Gateway a supprimé le `X-Company-Id` client et l'a remplacé par celui du JWT (entreprise 1). Pas de fuite des véhicules de l'entreprise 2.

### 3.6 Rôle insuffisant (DRIVER) en écriture via la Gateway → 403
```bash
DTOKEN="$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" -d '{"email":"driver1@acme.ma","password":"password"}' \
  | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')"
curl -s -o /dev/null -w "%{http_code}" -X POST http://localhost:8080/api/v1/fleet/vehicles \
  -H "Authorization: Bearer $DTOKEN" -H "Content-Type: application/json" \
  -d '{"registration":"IT-1","brand":"Volvo","model":"FH","year":2022}'
```
**Attendu** : `403` (écritures réservées à ADMIN/DISPATCHER). Avec le JWT admin → `201`.

### 3.7 Appel direct aux services (contournement de la Gateway)
```bash
curl -s -o /dev/null -w "%{http_code}" http://localhost:8082/api/v1/fleet/vehicles \
  -H "X-Company-Id: 1"
```
**Attendu** : échec de connexion (port 8082 non publié) ou, si le service est appelé en direct via le profil `dev-direct`, `401` sans `X-Internal-Token`.

```bash
curl -s -o /dev/null -w "%{http_code}" http://localhost:8081/api/v1/users \
  -H "X-Internal-Token: nimportesquoi"
```
**Attendu** : `401` (jeton interne invalide). Avec `X-Internal-Token` valide et profil normal, l'appel direct reste bloqué par l'absence de port publié.

### 3.8 Jeton expiré ou falsifié → 401
```bash
curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/v1/fleet/vehicles \
  -H "Authorization: Bearer faux.jeton.expire"
curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/v1/fleet/vehicles \
  -H "Authorization: Bearer <accessToken expiré>"
```
**Attendu** : `401` dans les deux cas.

### 3.9 Tests automatisés
```bash
cd services && mvn -pl auth-service test      # PasswordResetServiceTest, PasswordResetIT*
cd services && mvn -pl fleet-service test    # FleetSecurityIT*
cd services && mvn -pl api-gateway test      # GatewaySecurityTest
```
**Attendu** : tests verts (`*` : Testcontainers, s'exécutent si Docker est disponible).

---


## Notes

- Les coordonnées des points de routage sont approximatives (`data/config/points.json`).
- Les comptes de couverture OSM comptent les éléments présents ; une absence ne vaut pas absence de restriction terrain.
- Aucun secret en dur : tout passe par `.env`.

---

## Étape 4 — fleet-service (à lancer après auth-service)

Toutes les routes fleet exigent le header `X-Company-Id` (isolation inter-entreprises).

### 4.1 Connexion (déjà faite à l'étape 3a)
Récupérer un JWT admin depuis auth-service (pas nécessaire pour fleet ici, fleet utilise le header X-Company-Id directement).

### 4.2 Créer un véhicule
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8082/api/v1/fleet/vehicles \
  -H "X-Company-Id: 1" -H "Content-Type: application/json" \
  -d '{"registration":"99999 ZZ 20","brand":"Volvo","model":"FH","year":2022}'
```
**Attendu** : `201` avec `registration` = "99999 ZZ 20".

### 4.3 Matricule en double (même entreprise)
Même requête que 4.2 à nouveau → **Attendu : `409`** (matricule déjà utilisé).

### 4.4 RG1 — conducteur sur deux véhicules en même temps
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8082/api/v1/fleet/assignments \
  -H "X-Company-Id: 1" -H "Content-Type: application/json" \
  -d '{"driverId":1,"vehicleId":2,"startAt":"2025-06-01T08:00:00Z"}'
```
(conducteur 1 déjà affecté au véhicule 1 depuis le 2025-01-01 sans fin)
**Attendu : `409`** mentionnant RG1.

### 4.5 RG2 — camion en maintenance ne reçoit pas de mission
Véhicule 8 (ACME) est en statut MAINTENANCE.
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8082/api/v1/fleet/assignments \
  -H "X-Company-Id: 1" -H "Content-Type: application/json" \
  -d '{"driverId":1,"vehicleId":8,"startAt":"2025-06-01T08:00:00Z"}'
```
**Attendu : `409`** mentionnant maintenance.

### 4.6 RG3 — isolation inter-entreprises
```bash
curl -s -w "\n%{http_code}" http://localhost:8082/api/v1/fleet/vehicles -H "X-Company-Id: 999"
```
**Attendu : `200` avec tableau vide** (pas de fuite des véhicules de l'entreprise 1).  
Sans header `X-Company-Id` : **Attendu : `401`**.

### 4.7 Archivage bloqué si véhicule affecté
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8082/api/v1/fleet/vehicles/1/archive -H "X-Company-Id: 1"
```
**Attendu : `409`** (véhicule 1 a une affectation active — RG2).

### 4.8 Tests automatisés
```bash
cd services && mvn -pl fleet-service test
```
**Attendu** : `AssignmentServiceTest`, `VehicleServiceTest`, `CompanyIsolationTest` verts.

### 4.9 OpenAPI
```bash
curl -s http://localhost:8082/v3/api-docs | head -c 200
```
**Attendu** : document OpenAPI JSON.

---

## Étape 5 — tracking-service et simulateur

### 5.1 Démarrer
```bash
make up
make ps
```
**Attendu** : `smartfleet-tracking-service` UP (port 8083 en interne, non publié) ; `smartfleet-simulator` démarre sur commande.

### 5.2 Ingestion REST via la Gateway (JWT admin)
```bash
TOKEN="$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" -d '{"email":"admin@acme.ma","password":"password"}' \
  | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')"
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/tracking/positions \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"deviceId":"DEMO-1","lat":33.6285,"lon":-7.6050,"speedKmh":40,"heading":90,"recordedAt":"2025-06-01T08:00:00Z","source":"gps","simulated":false}'
```
**Attendu** : `201` avec `"status":"VALID"` (le Gateway a supprimé les en-têtes d'identité du client et les a réinjectés depuis le JWT).

### 5.3 Quarantaine — vitesse aberrante
Même requête que 5.2 avec `"speedKmh":250` → **Attendu : `202`** avec `"status":"QUARANTINED"` et une raison (« Vitesse aberrante »). La position n'est pas diffusée.

### 5.4 Quarantaine — doublon
Même requête que 5.2 à l'identique (même deviceId et timestamp) → **Attendu : `202`** avec raison « Doublon ».

### 5.5 Timestamp futur → rejet
`"recordedAt":"2099-01-01T00:00:00Z"` → **Attendu : `400`**.

### 5.6 Dernière position connue (hors-ordre sans corruption)
```bash
curl -s -w "\n%{http_code}" http://localhost:8080/api/v1/tracking/devices/DEMO-1/latest \
  -H "Authorization: Bearer $TOKEN"
```
**Attendu** : `200` avec lat/lon/speedKmh et `"simulated":false`. Une insertion avec timestamp antérieur arrivant après ne change pas la dernière position (max `recorded_at`).

### 5.7 Isolation inter-entreprises
```bash
DTOKEN="$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" -d '{"email":"driver1@globex.ma","password":"password"}' \
  | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')"
curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/v1/tracking/devices/DEMO-1/latest \
  -H "Authorization: Bearer $DTOKEN"
```
**Attendu** : `404` (l'entreprise 2 ne voit pas la position de l'entreprise 1).

### 5.8 Geofencing (cercle) + alerte ZONE_ENTRY
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/tracking/zones \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Derb Omar","type":"CIRCLE","centerLat":33.6285,"centerLon":-7.6050,"radiusM":1000,"minDwellMin":10}'
```
**Attendu** : `201`. Puis envoyer une position dans la zone (comme 5.2 avec lat 33.6290, lon -7.6055), puis :
```bash
curl -s http://localhost:8080/api/v1/tracking/alerts -H "Authorization: Bearer $TOKEN"
```
**Attendu** : une alerte `ZONE_ENTRY` existe. L'acquittement `POST /api/v1/tracking/alerts/{id}/acknowledge` par un DRIVER → `403` ; par l'ADMIN → `200`.

### 5.9 WebSocket/STOMP — positions en direct et autorisation d'abonnement
Client de test : connexion `ws://localhost:8080/ws` avec en-têtes `X-Company-Id: 1` et `X-Internal-Token`, trames `CONNECT` puis `SUBSCRIBE /topic/positions/1` → positions reçues en direct.
Un `SUBSCRIBE /topic/positions/2` avec `X-Company-Id: 1` est refusé par le serveur (abonnement non autorisé pour l'entreprise).

### 5.10 Simulateur — 100 véhicules en direct
```bash
make simulate   # démarre smartfleet-simulator (100 véhicules, 1 position / 10 s)
docker compose -f infra/docker-compose.yml logs -f simulator
```
**Attendu** : log `[SIMULÉ] Démarrage flux : 100 véhicules…` ; positions injectées dans tracking-service via la Gateway avec `"simulated":true`.

### 5.11 Historique multi-semaines (pour l'IA)
```bash
docker compose -f infra/docker-compose.yml run --rm simulator \
  python3 -m simulator history --weeks 4 --output /app/simulation_history.jsonl
```
**Attendu** : fichier JSONL de positions passées (plusieurs semaines), toutes étiquetées `simulated:true`.

### 5.12 Test de charge k6 — 100 véhicules visibles en direct < 3 s
```bash
# k6 requis : https://k6.io (brew install k6 / choco install k6 / apt install k6)
k6 run load-test/k6-tracking.js
```
**Attendu** : le check « 100 véhicules vus en direct en moins de 3 s » est OK.

### 5.13 Tests automatisés
```bash
cd services && mvn -pl tracking-service test   # unit + TrackingIngestionIT* (Docker)
cd simulator && pip install -r requirements.txt && pytest
```
**Attendu** : tests verts (`*` : Testcontainers, s'exécutent si Docker est disponible).

---

## Étape 6 — routing-ai-service (FastAPI)

### 6.1 Démarrer
```bash
make up
make ps
```
**Attendu** : `smartfleet-routing-ai-service` UP (port 8004 interne, non publié ; accessible via la Gateway).

### 6.2 Santé (source de routage active)
```bash
curl -s http://localhost:8080/api/v1/..  # via Gateway (JWT requis)
# En direct (réseau Docker uniquement) :
docker compose -f infra/docker-compose.yml exec routing-ai-service \
  python3 -c "import urllib.request; print(urllib.request.urlopen('http://localhost:8004/health').read().decode())"
```
**Attendu** : `{"status":"UP","service":"routing-ai-service","routing_source":"valhalla"}` quand Valhalla est joignable sur le réseau Docker, sinon `{"status":"UP","service":"routing-ai-service","routing_source":"fallback_simule"}` (réponse étiquetée comme simulée par ailleurs).

Règle du test : `routing_source` vaut soit `"valhalla"` soit `"fallback_simule"`, jamais autre chose.

### 6.3 Critère — Derb Omar → EMSI Roudani : au moins deux routes comparées avec justification
```bash
TOKEN="$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" -d '{"email":"admin@acme.ma","password":"password"}' \
  | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')"
curl -s -X POST http://localhost:8080/api/v1/routes/compare \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"origin":{"lat":33.6285,"lon":-7.6050},"destination":{"lat":33.5690,"lon":-7.5850},
       "truck":{"height_m":4.0,"weight_t":40,"width_m":2.6,"length_m":16.5}}'
```
**Attendu** : `200` avec `routes` de longueur ≥ 2, chacune avec `score.J`, `justification` non vide, `traffic.source="simulation-horaire"`, et `meta.source` + `meta.generated_at`.
Si Valhalla n'est pas joignable, les routes portent `source="fallback_simule"` et `simulated=true` (étiquetées simulées).

### 6.4 Gabarit — route éliminée (contrainte dure)
```bash
curl -s -X POST http://localhost:8080/api/v1/routes/compare \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"origin":{"lat":33.6285,"lon":-7.6050},"destination":{"lat":33.5690,"lon":-7.5850},
       "truck":{"height_m":5.5,"weight_t":60,"width_m":3.0,"length_m":18.0}}'
```
**Attendu** : les routes incompatibles ont `compatible=false` et une `restriction_flags` expliquant la contrainte ; les restrictions inconnues sont listées dans `unknown_restrictions` (jamais déclarées sûres).

### 6.5 VRP OR-Tools (6 points, capacité + fenêtres)
```bash
curl -s -X POST http://localhost:8080/api/v1/vrp/solve \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"points":[
        {"id":"depot","lat":33.6,"lon":-7.6,"demand":0},
        {"id":"p1","lat":33.61,"lon":-7.61,"demand":10,"time_window_start":"08:00","time_window_end":"18:00"},
        {"id":"p2","lat":33.62,"lon":-7.62,"demand":10,"time_window_start":"08:00","time_window_end":"18:00"},
        {"id":"p3","lat":33.63,"lon":-7.63,"demand":10,"time_window_start":"08:00","time_window_end":"18:00"},
        {"id":"p4","lat":33.64,"lon":-7.64,"demand":10,"time_window_start":"08:00","time_window_end":"18:00"},
        {"id":"p5","lat":33.65,"lon":-7.65,"demand":10,"time_window_start":"08:00","time_window_end":"18:00"}],
       "vehicles":[{"id":"v1","capacity":100}],"depot_point_id":"depot"}'
```
**Attendu** : `200` avec `routes`, `total_cost_mad`, `solver="ortools"`, `unfulfilled_constraints=[]` ; `meta.source` commence par `ortools`.

### 6.6 Détection de déviation (heuristique)
```bash
curl -s -X POST http://localhost:8080/api/v1/detection/deviation \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"planned_polyline":[{"lat":33.6,"lon":-7.6},{"lat":33.5,"lon":-7.5}],
       "actual_track":[{"lat":33.6,"lon":-7.6},{"lat":34.2,"lon":-7.0}],"threshold_m":100}'
```
**Attendu** : `deviated=true`, `kind="heuristic"`, `explanation` mentionnant la distance maximale.

### 6.7 Détection d'outliers (DBSCAN + Isolation Forest)
```bash
curl -s -X POST http://localhost:8080/api/v1/detection/outliers \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '[{"lat":33.6,"lon":-7.6,"speed_kmh":30},{"lat":33.6005,"lon":-7.6,"speed_kmh":31},
       {"lat":33.601,"lon":-7.6,"speed_kmh":32},{"lat":33.6015,"lon":-7.6,"speed_kmh":33},
       {"lat":33.602,"lon":-7.6,"speed_kmh":34},{"lat":33.6025,"lon":-7.6,"speed_kmh":35},
       {"lat":33.603,"lon":-7.6,"speed_kmh":36},{"lat":33.6035,"lon":-7.6,"speed_kmh":37},
       {"lat":33.604,"lon":-7.6,"speed_kmh":38},{"lat":33.6045,"lon":-7.6,"speed_kmh":39},
       {"lat":34.5,"lon":-6.0,"speed_kmh":180}]'
```
**Attendu** : `200` avec `clusters`, `noise_indices`, `anomaly_scores`, `model_kind="model"`, `model_version` non null, `explanation` distinguant heuristique (DBSCAN) et modèle (Isolation Forest).

### 6.8 Tests automatisés
```bash
cd services/routing-ai-service && pip install -r requirements.txt && python3 -m pytest
```
**Attendu** : 21 tests verts (adaptateurs, score, détection, VRP, API).

---

## Étape 7-pré — Réseau Docker Valhalla (suite de l'étape 6)

### 7-pré.1 Démarrer Valhalla sur le réseau partagé
```bash
make up                # pile principale (réseau smartfleet-net)
make data-up           # Valhalla sur le réseau externe smartfleet-net (docker-compose.data.yml)
make ps
```
**Attendu** : `smartfleet-valhalla` UP sur le réseau `smartfleet-net` ; `routing-ai-service` peut le joindre par son nom DNS `valhalla:8002`.

### 7-pré.2 Endpoint /health indique la source de routage
```bash
docker compose -f infra/docker-compose.yml exec routing-ai-service \
  python3 -c "import urllib.request; print(urllib.request.urlopen('http://localhost:8004/health').read().decode())"
```
**Attendu** : `{"status":"UP","service":"routing-ai-service","routing_source":"valhalla"}` quand Valhalla est joignable, sinon `routing_source:"fallback_simule"` (jamais d'autre valeur). La réponse est testée par `test_health`.

---

## Étape 7 — mission-service (expéditions + missions)

### 7.1 Démarrer
```bash
make up
make ps
```
**Attendu** : `smartfleet-mission-service` UP sur le réseau Docker (port 8084 non publié), enregistré dans Eureka, joignable via la Gateway. Flyway applique `V1__init_mission.sql` et `V2__demo_data_mission.sql` (schéma `mission`).

### 7.2 Connexion via la Gateway (RFC: le client ne voit pas les services en direct)
```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" -d '{"email":"admin@acme.ma","password":"password"}' | ...
```
Le JWT contient `companyId`=1, `role`=ADMIN. Toutes les routes `/api/v1/missions/**` exigent ce JWT (401 sinon). L'appel direct à `localhost:8084` échoue (port non publié).

### 7.3 Créer une expédition (collecte et livraison)
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/shipments \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"reference":"EXP-E2E","clientId":1,"originName":"Derb Omar","originLat":33.6285,"originLon":-7.6050,
       "destName":"EMSI Roudani","destLat":33.5690,"destLon":-7.5850,
       "cargoDescription":"Ciment en vrac","cargoWeightKg":24000,
       "pickupAt":"2025-06-01T06:00:00Z","deliveryAt":"2025-06-01T12:00:00Z"}'
```
**Attendu** : `201` avec l'expédition créée (statut `CONFIRMÉE`), isolée par entreprise.

### 7.4 Créer une mission (BROUILLON)
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/missions \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"reference":"MIS-E2E-1","shipmentId":1,"driverId":1,"vehicleId":1,
       "originName":"Derb Omar","originLat":33.6285,"originLon":-7.6050,
       "destName":"EMSI Roudani","destLat":33.5690,"destLon":-7.5850,
       "cargoDescription":"Ciment en vrac","cargoWeightKg":24000,
       "stops":[{"seq":1,"type":"CHARGEUR","locationName":"Derb Omar","lat":33.6285,"lon":-7.6050},
                {"seq":2,"type":"LIVRAISON","locationName":"EMSI Roudani","lat":33.5690,"lon":-7.5850}]}'
```
**Attendu** : `201` avec `status`=`BROUILLON`. La création appelle fleet-service (véhicule + profil camion + conducteur) et vérifie :
- RG2 : véhicule en maintenance → `409` mentionnant maintenance ;
- compatibilité charge (cargoWeightKg ≤ payload du profil) → `409` sinon ;
- gabarit/poids transmis à routing-ai-service pour la recommandation.

### 7.5 Validation du dispatcher avant publication (BROUILLON → ASSIGNÉE)
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/missions/{id}/validate \
  -H "Authorization: Bearer $TOKEN"
```
**Attendu** : `200` avec `status`=`ASSIGNÉE`. Seuls ADMIN/DISPATCHER peuvent valider (DRIVER → `403`).

### 7.6 Démarrage par le chauffeur assigné (ASSIGNÉE → EN_COURS)
```bash
# TOKEN du conducteur assigné (driverId=1)
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/missions/{id}/start \
  -H "Authorization: Bearer $DTOKEN"
```
**Attendu** : `200` avec `status`=`EN_COURS` et `startedAt` renseigné. Un chauffeur non assigné (ou un rôle non DRIVER) → `403`.

### 7.7 RG1 — conducteur sur deux missions actives
Conducteur déjà affecté à une mission non terminée → création d'une deuxième mission avec ce conducteur → `409` mentionnant RG1.

### 7.8 Suspension et reprise
`POST /api/v1/missions/{id}/suspend` → `SUSPENDUE` ; `POST /api/v1/missions/{id}/resume` → `EN_COURS` (chauffeur assigné ou dispatcher).

### 7.9 Preuve de livraison (signature, photo, horodatage, MinIO)
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/missions/{id}/proof \
  -H "Authorization: Bearer $DTOKEN" -H "Content-Type: application/json" \
  -d '{"signatureName":"Réceptionnaire","photoDataBase64":"...",
       "signedAt":"2025-06-01T10:30:00Z","deliveredAt":"2025-06-01T10:30:00Z",
       "lat":33.5690,"lon":-7.5850}'
```
**Attendu** : `200` avec `photoUrl` (stocké sur MinIO, clé `proofs/{companyId}/{missionId}/photo.jpg`).

### 7.10 Clôture (EN_COURS → TERMINÉE, nécessite une preuve)
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/missions/{id}/complete \
  -H "Authorization: Bearer $DTOKEN"
```
**Attendu** : `200` avec `status`=`TERMINÉE` et `completedAt`. Sans preuve de livraison déposée → `409`. Seul le chauffeur assigné peut clôturer (403 sinon).

### 7.11 Recommandation de route via routing-ai-service
```bash
curl -s -w "\n%{http_code}" -X POST http://localhost:8080/api/v1/missions/{id}/route \
  -H "Authorization: Bearer $TOKEN"
```
**Attendu** : `200` avec `routeId`, `routeDistanceKm`, `routeDurationMin`, `routeJustification` renseignés depuis routing-ai-service (source `valhalla` ou `fallback_simule` étiquetée).

### 7.12 Historique des statuts + audit
```bash
curl -s http://localhost:8080/api/v1/missions/{id}/history -H "Authorization: Bearer $TOKEN"
curl -s http://localhost:8080/api/v1/missions/{id}/audit -H "Authorization: Bearer $TOKEN"
```
**Attendu** : historique avec au moins `BROUILLON→ASSIGNÉE→EN_COURS→TERMINÉE` ; audit contenant une ligne `CREATED`, `VALIDATED`, `STARTED`, `PROOF_UPLOADED`, `COMPLETED` (champ `source` = `manuel` ou `api`, jamais une restriction déclarée sûre).

### 7.13 Isolation inter-entreprises
L'entreprise 2 (JWT companyId=2) ne voit pas les missions de l'entreprise 1 : `GET /api/v1/missions/{id}` → `404` ; `POST` création liée à l'entreprise 1 uniquement. Sans header `X-Company-Id` → `401` ; sans `X-Internal-Token` → `401`.

### 7.14 Eureka et OpenAPI
```bash
curl -s http://localhost:8080/api/v1/missions/swagger-ui/index.html   # via Gateway
curl -s http://localhost:8761/eureka/apps                            # MISSION-SERVICE enregistré
```
**Attendu** : document OpenAPI JSON pour mission-service ; `MISSION-SERVICE` présent dans Eureka.

### 7.15 Tests automatisés
```bash
cd services && mvn -pl mission-service test
```
**Attendu** : `MissionStateMachineTest`, `MissionServiceTest` (mocks fleet/routing/MinIO) verts ; `MissionSecurityIT` (Testcontainers, scénario « créer et exécuter une mission » bout-en-bout) vert si Docker est disponible.

Critère de l'étape 7 : le scénario « créer une expédition → créer une mission (BROUILLON) → valider (dispatcher) → démarrer (chauffeur assigné) → déposer une preuve → clôturer (TERMINÉE) » passe en test de bout en bout, avec historique des statuts et audit complets.

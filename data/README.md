# data — Données géographiques et routage camion (Étape 2)

Répertoire des données et scripts pour le routage poids lourds (Valhalla) et les zones de vigilance (écoles, restrictions routières).

## Pipeline (reproductible)

1. `01_prepare_region.sh` — télécharge `morocco-latest.osm.pbf` (Geofabrik) et le découpe sur Casablanca si `REGION=casablanca`.
2. `02_build_valhalla_tiles.sh` — génère les tuiles Valhalla via `valhalla_build_config` + `valhalla_build_tiles` dans un volume Docker natif.
3. `docker-compose.data.yml` — lance le service Valhalla avec ce volume (`port 8002`).
4. `03_extract_from_osm.sh` — extrait écoles/zones sensibles et restrictions camion (maxheight, maxweight, maxwidth, hgv=no) depuis le même PBF, export GeoJSONSeq.
5. `04_load_postgis.sh` — charge par lots (COPY, sans chargement mémoire complet) dans le schéma `gis` de PostgreSQL+PostGIS, index spatiaux.
6. `05_coverage_report.sh` — comptage écoles et restrictions pour la région entière ET pour Casablanca séparément.
7. `06_test_routes.sh` — requêtes Valhalla camion (profil `truck`) :
   Derb Omar → EMSI Roudani ; Casablanca → Tanger Med ; Casablanca → Marrakech.

## Configuration

Variables dans `.env` (exemple `.env.example`) : `REGION` (morocco|casablanca), `BBOX_CASABLANCA`, `VALHALLA_IMAGE`, `VALHALLA_PORT`, `VALHALLA_CONCURRENCY`, `VALHALLA_DATA_VOLUME`, `DATA_LOAD_BATCH`.

## Ressources nécessaires (Maroc entier)

- Disque : ~5-10 Go (PBF 234 Mo + tuiles Valhalla + index PostGIS).
- RAM : 6-12 Go recommandées pendant `valhalla_build_tiles` (transitoire).
- Temps : 5-20 min pour la construction des tuiles Maroc selon la machine.

Sur Docker Desktop, allouer au moins **4 vCPU et 8-12 Go de mémoire** et laisser de l'espace disque (voir `docs/data.md`).

## Licence et attribution

Toutes les données proviennent d'OpenStreetMap (Geofabrik) et sont sous licence **ODbL 1.0**.
Attribution obligatoire dans l'interface : `© OpenStreetMap contributors` (détails dans `docs/data.md`).

Les données simulées (positions GPS, flotte) restent étiquetées « simulé » et ne doivent jamais être présentées comme réelles.

## Scripts

Consulter `docs/data.md` pour la liste exacte des commandes à lancer, dans l'ordre.

# Données géographiques — Étape 2 (OpenStreetMap, ODbL 1.0)

## Licence et attribution (obligatoire)

Toutes les données géographiques proviennent d'OpenStreetMap via Geofabrik et sont diffusées sous la licence **ODbL 1.0**.
Attribution à afficher dans l'interface (mode sombre et mode clair) :

> `© OpenStreetMap contributors`

Références :
- Geofabrik (téléchargement) : https://download.geofabrik.de/africa/morocco/
- OpenStreetMap / ODbL : https://opendatacommons.org/licenses/odbl/1.0/
- Valhalla (routage, profil truck) : https://valhalla.github.io/valhalla/

Honneteté : les données OSM sont des approximations du terrain. Toute restriction ou estimation (temps, coût, risque, trafic) doit porter une indication de source et de fraîcheur ; une estimation de risque n'est jamais une garantie. Une restriction inconnue est signalée comme inconnue, jamais comme sûre.

## Source de données

- Réseau routier : extrait OSM du **Maroc entier** (`morocco-latest.osm.pbf`, ~234 Mo, Geofabrik).
- Cas de démonstration principal : **Casablanca** (Derb Omar → EMSI Roudani).
- Région configurable dans `.env` via `REGION` (morocco par défaut ; casablanca pour découper par bbox et développer vite).

## Pipeline et scripts

| Étape | Script | Rôle |
|---|---|---|
| 1 | `data/scripts/01_prepare_region.sh` | Télécharge le PBF Geofabrik ; découpe Casablanca si `REGION=casablanca` |
| 2 | `data/scripts/02_build_valhalla_tiles.sh` | Construit les tuiles Valhalla (`valhalla_build_config` + `valhalla_build_tiles`) |
| — | `infra/docker-compose.data.yml` | Lance Valhalla (port 8002) sur les tuiles construites |
| 3 | `data/scripts/03_extract_from_osm.sh` | Extrait écoles/zones sensibles et restrictions camion depuis le PBF (GeoJSONSeq) |
| 4 | `data/scripts/04_load_postgis.sh` | Charge par lots dans le schéma `gis` de PostGIS (index spatiaux) |
| 5 | `data/scripts/05_coverage_report.sh` | Rapport de couverture (région entière vs Casablanca) |
| 6 | `data/scripts/06_test_routes.sh` | Tests de routage camion Valhalla |

## Tables créées (schéma `gis`)

- `gis.schools` : écoles / maternelles / collèges / universités (géométrie, catégorie).
- `gis.restrictions` : restrictions routières camion (maxheight, maxweight, maxwidth, hgv=no) depuis OSM, source=`osm`.
- `gis.restrictions_manual` : restrictions vérifiées manuellement, source=`manuel`.
- Index spatiaux GiST sur `geom` ; index sur `hgv` et `maxheight`/`maxweight`/`maxwidth`.

## Ressources nécessaires (Maroc entier)

| Ressource | Recommandé |
|---|---|
| Disque | 5-10 Go (PBF + tuiles Valhalla + index PostGIS) |
| RAM | 6-12 Go pendant `valhalla_build_tiles` (transitoire) |
| Temps | 5-20 min pour les tuiles selon la machine |
| CPU | 4 vCPU recommandés |

## Réglages Docker Desktop recommandés

Pour construire et servir les tuiles du Maroc entier dans Docker Desktop :

- **Mémoire : 8-12 Go** (Valhalla est gourmand en RAM pendant le build des tuiles).
- **CPU : 4 vCPU** minimum.
- **Espace disque : >= 20 Go libres** (le dossier `data/out/` est ignoré par Git mais occupe de l'espace).
- Docker Desktop sur Windows/Mac : activer WSL2 backend (Windows) et ne pas limiter le swap trop bas.

Ces réglages s'appliquent à `docker-compose.data.yml` (service `valhalla`) et aux conteneurs osmium/valhalla lancés par les scripts.

## Cas de démonstration

Trajet principal (Casablanca) : **Derb Omar → EMSI Roudani**.
Trajets longue distance de validation : **Casablanca → Tanger Med** et **Casablanca → Marrakech** (profil camion `truck`).

## Données simulées vs réelles

Réel (ODbL, attribution) : réseau routier, ponts, sens uniques, restrictions, écoles issues d'OSM.
Simulé et étiqueté « simulé » : positions GPS des camions, flotte, conducteurs, missions, trafic horaire. Jamais présenté comme réel.

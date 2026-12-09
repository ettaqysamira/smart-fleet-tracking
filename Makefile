.DEFAULT_GOAL := help
.SILENT: help

COMPOSE ?= docker compose -f infra/docker-compose.yml
ENV_FILE ?= .env

help: ## Afficher l'aide du Makefile
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "\033[36m%-20s\033[0m %s\n", $$1, $$2}'

env: ## Créer .env depuis .env.example s'il est absent
	@if [ ! -f $(ENV_FILE) ]; then cp .env.example $(ENV_FILE); echo "→ $(ENV_FILE) créé depuis .env.example"; fi

up: env ## Démarrer toute la pile (build des images incluse)
	$(COMPOSE) --env-file $(ENV_FILE) up -d --build

down: env ## Arrêter et supprimer les conteneurs et réseaux
	$(COMPOSE) --env-file $(ENV_FILE) down

logs: env ## Suivre les logs des conteneurs (service optionnel: make logs s=discovery)
	$(COMPOSE) --env-file $(ENV_FILE) logs -f -t $(s)

ps: env ## État des conteneurs
	$(COMPOSE) --env-file $(ENV_FILE) ps

restart: env ## Redémarrer un service (ex: make restart s=api-gateway)
	$(COMPOSE) --env-file $(ENV_FILE) restart $(s)

test: ## Lancer les tests des modules Java (nécessite Maven)
	mvn -B -pl services/api-gateway,services/discovery,services/config-server,services/tracking-service test

simulate: env ## Démarre le simulateur (100 véhicules) via Docker Compose
	$(COMPOSE) --env-file $(ENV_FILE) up -d --build simulator

test-ai: ## Tests Python du routing-ai-service (nécessite pip)
	cd services/routing-ai-service && pip install -q -r requirements.txt && python3 -m pytest

clean: env ## Supprimer conteneurs, réseaux, volumes et images du projet
	$(COMPOSE) --env-file $(ENV_FILE) down --volumes --rmi all

rebuild: down up ## Reconstruire et redémarrer toute la pile

DATA_COMPOSE ?= docker compose -f infra/docker-compose.data.yml

data-region: env ## Prépare la région OSM (télécharge Maroc, découpe Casablanca si REGION=casablanca)
	bash data/scripts/01_prepare_region.sh

data-tiles: env ## Construit les tuiles Valhalla pour la région active
	bash data/scripts/02_build_valhalla_tiles.sh

data-extract: env ## Extrait écoles et restrictions camion depuis le PBF (GeoJSONSeq)
	bash data/scripts/03_extract_from_osm.sh

data-up: env ## Démarre le service Valhalla (port 8002)
	$(DATA_COMPOSE) --env-file $(ENV_FILE) up -d

data-down: ## Arrête le service Valhalla
	$(DATA_COMPOSE) --env-file $(ENV_FILE) down

data-import: env ## Charge écoles et restrictions dans PostGIS (par lots, schéma gis)
	bash data/scripts/04_load_postgis.sh

data-report: env ## Rapport de couverture écoles/restrictions (région + Casablanca)
	bash data/scripts/05_coverage_report.sh

data-route: env ## Tests de routage camion Valhalla (3 trajets)
	bash data/scripts/06_test_routes.sh

data-all: data-region data-tiles data-extract data-up data-import data-report data-route ## Pipeline complète Étape 2

.PHONY: help env up down logs ps restart test clean rebuild data-region data-tiles data-extract data-up data-down data-import data-report data-route data-all

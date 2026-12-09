# Rapport d'analyse — Smart Fleet (PFA EMSI DSI 2026-2027)

## 1. Présentation

Smart Fleet est une plateforme de supervision et d'aide à la décision pour une flotte de poids lourds, menée à deux (Samira Ettaqy, Anass Haimoud) sur 8 semaines, niveau professionnel et démontrable en soutenance.

Le package Java racine est `ma.emsi.smartfleet`. Le dépôt cible est `smart-fleet`. Aujourd'hui, le dossier ne contient pas encore de dépôt Git initialisé (un `.gitignore` existe, mais pas de `.git`).

Fonctions couvertes :
- Tracking GPS temps réel, historique et replay des trajectoires.
- Geofencing et alertes.
- Missions et preuves de livraison (MinIO).
- Routage adapté aux camions (gabarit, poids) et optimisation de tournées (OR-Tools).
- Analyse d'anomalies.

Cas d'usage directeur : un camion va de Derb Omar à EMSI Roudani (Casablanca) ; le système compare les routes admissibles (temps, distance, coût, zones scolaires, risque) et propose une route justifiée.

## 2. Architecture

Le dépôt est un monorepo organisés ainsi :

`services/` contient les microservices Java : `api-gateway` (Spring Cloud Gateway, point d'entrée sur le port 8080), `discovery` (Eureka, 8761), `config-server` (Spring Cloud Config, 8888), `auth-service` (JWT, 8081), `fleet-service` (véhicules, conducteurs, affectations, 8082), `mission-service` (missions, statut, audit, preuves), `tracking-service` (WebSocket/STOMP, positions, zones, alertes) et `routing-ai-service` (Python FastAPI, moteur de routage camion). Chaque service Java possède son Dockerfile multi-stage, son `application.yml`, ses migrations Flyway (`db/migration`) et ses tests JUnit 5 / Testcontainers.

L'infrastructure (`infra/docker-compose.yml`) rassemble PostgreSQL + PostGIS (schéma par service), RabbitMQ et MinIO, avec un `docker-compose.data.yml` pour la stack géographique (Valhalla, tuiles, import PostGIS).

Le front dispatcher est `web/` (React + TypeScript + Vite, Tailwind, shadcn/ui, TanStack Query, React Router, MapLibre GL, Recharts, Framer Motion). `pwa-driver/` est la PWA chauffeur (mobile first), encore squelettique (un seul README pour l'instant). `simulator/` est un simulateur GPS Python (100 véhicules, injection de positions, détection d'anomalies, client Valhalla) avec des tests pytest.

`data/` pilote l'Étape 2 géographique : téléchargement du PBF Maroc (Geofabrik, ODbL 1.0), découpe Casablanca, tuiles Valhalla, extraction écoles/restrictions, import PostGIS, rapports de couverture et tests de routage (3 trajets : Derb Omar → EMSI Roudani, Casablanca → Tanger Med, Casablanca → Marrakech).

`docs/` contient `CONTRIBUTING.md` (conventions de commit et de branche), `TESTS-A-FAIRE.md`, `data-model.md`, `data.md` et des références de design. `.github/workflows/ci.yml` exécute le build Java (`mvn verify`, JDK 21) et valide le fichier Docker Compose.

## 3. Règles produit non négociables (CLAUDE.md)

- Un conducteur ne peut être sur deux véhicules en même temps.
- Un camion en maintenance ne reçoit pas de mission.
- Une restriction routière bloquante élimine la route.
- Une restriction inconnue est signalée comme inconnue, jamais comme sûre (ajout possible avec source "manuel").
- La proximité d'une école est un facteur de vigilance, pas une interdiction.
- Toute optimisation doit être validée par le dispatcher.
- Isolation stricte des données entre entreprises (filtre d'entreprise + aspect dans chaque service Java).
- Chaque modification de mission génère un événement d'audit.
- Les estimations de trafic, coût et risque portent une indication de source et de fraîcheur ; une estimation de risque n'est jamais une garantie.

## 4. État d'avancement

Le socle (Étape 1) est implémenté : services Java, gateway, discovery, config-server, sécurité JWT/RBAC, isolation par entreprise, événements d'audit, et l'ensemble se lance via `make up` (Docker Compose avec healthchecks et dépendances ordonnées). Les tests unitaires et d'intégration (JUnit, Testcontainers, pytest, Vitest, Playwright) sont écrits mais n'ont pas été exécutés dans l'environnement de l'agent, faute de Docker disponible localement.

L'Étape 2 (données géographiques) est spécifiée et scriptée (`data/scripts`, `data/sql`, `make data-all`), mais non encore exécutée : pas de données OSM téléchargées, pas de service Valhalla tourné, pas d'import PostGIS.

Le front `web/` contient une base fonctionnelle (pages, composants header/fab/empty-state/RouteCard, store TanStack Query, page de design system) mais reste incomplet sur les pages métier (tableau de bord contrôle, missions, geofencing). La PWA chauffeur n'est pas encore codée.

Un dossier `apercu-visuel/` propose cinq maquettes HTML (tableau de bord sombre/clair, plan de mission, vue chauffeur, aperçu global) servant de référence visuelle.

## 5. Points de vigilance

Aucun secret n'est en dur ; `.env.example` doit être copié en `.env` avant tout lancement. Le simulateur et les données simulées doivent rester étiquetés "simulé". L'inspiration sur un dépôt tiers (type Fleetbase) ne peut concerner que l'architecture et les idées, pas le code (licence AGPL).

Les principaux risques restants pour la soutenance : exécution de la pipeline géographique (données Maroc/Valhalla), complétion du front dispatcher et de la PWA chauffeur, exécution des suites de tests, et passage en production Kubernetes (k3s/minikube), prévu pour une étape ultérieure.

## 6. Recommandations

1. Initialiser le dépôt Git et commettre l'état actuel avec des messages conventionnels.
2. Créer `.env` à partir de `.env.example`, puis lancer `make up` et vérifier les healthchecks et Eureka.
3. Exécuter la pipeline `make data-all` pour disposer des données Casablanca et valider le routage camion.
4. Lancer les tests de chaque service (`make test`, `test-ai`) et corriger les échecs avant la démo.
5. Compléter le front dispatcher (contrôle de flotte, missions, alertes) et coder la PWA chauffeur en s'appuyant sur les maquettes de `apercu-visuel/`.
6. Préparer le résumé de 10 lignes exigé par la méthodologie à la fin de chaque étape.
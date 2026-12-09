# Smart Fleet

Plateforme de supervision et d'aide à la décision pour une flotte de poids lourds : tracking GPS temps réel, historique et replay des trajectoires, geofencing et alertes, missions et preuve de livraison, routage adapté aux camions (gabarit, poids), optimisation de tournées (OR-Tools), analyse d'anomalies.

Cas d'usage directeur : un camion va de Derb Omar à EMSI Roudani (Casablanca) ; le système compare des routes admissibles (temps, distance, coût, zones scolaires, risque) et propose une route justifiée.

Projet PFA EMSI — filière DSI 2026-2027, réalisé par **Samira Ettaqy** et **Anass Haimoud**, 8 semaines. Niveau professionnel, démontrable en soutenance.

## Architecture (schéma)

```mermaid
graph TB
    U[Utilisateur] --> G["API Gateway :8080"]

    subgraph INFRA[Infrastructure Docker Compose]
        PG[("PostgreSQL + PostGIS")]
        RMQ[RabbitMQ]
        MINIO[MinIO<br/>preuves de livraison]
    end

    subgraph SERVICES[Services Java - microservices]
        D["Discovery - Eureka :8761"]
        C["Config Server :8888"]
        A["Auth :8081"]
        F["Fleet"]
        M["Mission + audit"]
        T["Tracking (WebSocket/STOMP)"]
        R["Routing-AI - FastAPI"]
    end

    G -->|découverte| D
    G -->|configuration| C
    C --> D
    D --> A & F & M & T & R
    F & M & T & R --> PG
    M --> MINIO
    T & A & M --> RMQ
```

Le schéma est volontairement simple : les services applicatifs (auth, fleet, mission, tracking, routing-ai) ainsi que le moteur de routage (Valhalla en conteneur local) seront intégrés aux prochains pas.

## Structure du dépôt (Étape 1 — Socle)

```
smart-fleet/
├── CLAUDE.md                      # Règles de projet, stack, méthodologie
├── README.md                      # (ce fichier)
├── .gitignore
├── .env.example                   # Variables d'environnement (sans secrets en dur)
├── Makefile                       # up / down / logs / test / ps / clean
├── pom.xml                        # Parent Maven (packaging pom)
│
├── services/                      # Services backend Java
│   ├── pom.xml                    # Agrégateur des modules
│   ├── api-gateway/               # Spring Cloud Gateway + Actuator
│   ├── discovery/                 # Eureka Server
│   └── config-server/             # Spring Cloud Config Server (natif)
│
├── infra/                         # Infrastructure Docker Compose
│   ├── docker-compose.yml
│   └── postgres/initdb/01-extensions.sql
│
├── web-dispatcher/                # SPA dispatcher (à venir)
├── pwa-driver/                   # PWA chauffeur (à venir)
├── simulator/                    # Simulateur GPS (à venir)
├── data/                         # Données OSM, écoles, restrictions (à venir)
├── docs/                         # Documentation
│   ├── CONTRIBUTING.md           # Conventions de commit et de branche
│   └── design/references/notes.md
│
└── .github/workflows/ci.yml      # Build + tests
```

## Prérequis

- Docker et Docker Compose v2
- `make` (optionnel, pour utiliser le Makefile)

## Démarrage rapide

```bash
# Copier le fichier d'exemple d'environnement
cp .env.example .env
# Démarrer toute la pile (build des images inclus)
make up
```

Après `make up` :

| Service | URL | Usage |
|---|---|---|
| Eureka (discovery) | http://localhost:8761 | Services enregistrés |
| Config Server | http://localhost:8888 | Configuration centralisée |
| API Gateway | http://localhost:8080 | Point d'entrée unique |
| auth-service | http://localhost:8081 | Authentification JWT |
| fleet-service | http://localhost:8082 | Véhicules, conducteurs, affectations |
| MinIO Console | http://localhost:9001 | Stockage des preuves de livraison |
| RabbitMQ Management | http://localhost:15672 | Files (user/pass dans .env) |
| PostgreSQL+PostGIS | localhost:5432 | Bases des services |

Les images Java sont construites automatiquement par les Dockerfiles multi-stage ; aucun Maven n'est nécessaire sur la machine hôte.

Commandes Makefile : `up`, `down`, `logs`, `ps`, `restart s=<service>`, `test`, `clean`, `rebuild`.

## Décisions de l'Étape 1

- **Spring Boot 3.4.x** et **Spring Cloud 2024.0.x** (Java 21).
- Les services Java s'enregistrent dans Eureka ; le Config Server est natif (fichiers locaux montés dans le conteneur).
- `make up` build et démarre tout en une commande (compose avec healthchecks et dépendances ordonnées).
- Kubernetes (k3s/minikube) est prévu pour une étape ultérieure.

## Données géographiques (Étape 2 — en complément)

Les données réelles (réseau routier, écoles, restrictions) viennent d'OpenStreetMap (Geofabrik, ODbL) et sont gérées dans `data/` (voir `docs/data.md`) :

| Cible | Commande | Rôle |
|---|---|---|
| Région | `make data-region` | Télécharge/découpe le PBF (REGION=morocco|casablanca) |
| Tuiles Valhalla | `make data-tiles` | Construit les tuiles routage camion |
| Service Valhalla | `make data-up` | Lance Valhalla (port 8002) |
| Import PostGIS | `make data-import` | Charge écoles + restrictions par lots |
| Couverture | `make data-report` | Nombre écoles/restrictions (région + Casablanca) |
| Tests routage | `make data-route` | 3 trajets camion (Casablanca, Tanger Med, Marrakech) |
| Tout | `make data-all` | Pipeline complète ci-dessus |

Licence des données : ODbL 1.0 — attribution `© OpenStreetMap contributors` requise dans l'interface.

## Conventions et qualité

- Commits conventionnels : voir `docs/CONTRIBUTING.md`.
- Tests : JUnit 5 + Testcontainers (Java), pytest (Python), Vitest + Playwright (frontend).
- Aucun secret en dur : `.env.example` seul.
- Inspirer d'un dépôt GitHub uniquement en architecture/idées, vérifier la licence (Fleetbase est AGPL, ne pas s'en inspirer pour du code).

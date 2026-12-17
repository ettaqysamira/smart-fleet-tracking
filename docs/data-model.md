# Modèle de données — Smart Fleet

Architecture **database per service** : chaque microservice possède sa base (ou son schéma PostGIS dédié). Les liens entre services sont **logiques** (identifiants référencés, pas de clé étrangère inter-bases) et transitent par API ou événements RabbitMQ.

## 1. ER conceptuel global

```mermaid
erDiagram
    ENTREPRISE ||--o{ UTILISATEUR : "emploie"
    ENTREPRISE ||--o{ VEHICULE : "possède"
    ENTREPRISE ||--o{ CONDUCTEUR : "emploie"
    ENTREPRISE ||--o{ CLIENT : "commercialise"
    UTILISATEUR }o--|| ROLE : "a pour rôle"

    VEHICULE ||--|| PROFIL_CAMION : "définit"
    VEHICULE ||--o| DISPOSITIF_GPS : "équipé de"
    CONDUCTEUR ||--o{ AFFECTATION : "conduit"
    VEHICULE ||--o{ AFFECTATION : "est affecté"
    DISPOSITIF_GPS ||--o{ POSITION : "émet"
    DISPOSITIF_GPS ||--o{ TRAJET : "enregistre"
    TRAJET ||--o{ POSITION : "regroupe"
    TRAJET ||--o{ ARRET : "contient"
    TRAJET }o--o| POINT : "depart (#PtDep)"
    TRAJET }o--o| POINT : "arrivee (#PtArr)"
    TRAJET ||--o{ PASSAGE : "passe par"
    POINT ||--o{ PASSAGE : "est traverse"

    ZONE ||--o{ EVENEMENT_ZONE : "déclenche"
    EVENEMENT_ZONE ||--o{ ALERTE : "génère"
    VEHICULE ||--o{ EVENEMENT_ZONE : "selon position"

    CLIENT ||--o{ EXPEDITION : "commande"
    EXPEDITION ||--o{ MISSION : "donne lieu à"
    MISSION ||--o{ ARRET_MISSION : "ordonne"
    MISSION ||--o{ ITINERAIRE : "propose"
    ITINERAIRE ||--o{ ALTERNATIVE : "compare"
    MISSION ||--o| RECOMMANDATION : "reçoit"
    MISSION ||--o| PREUVE_LIVRAISON : "prouve"
    MISSION ||--o{ AUDIT : "trace"

    RESTRICTION }o--o{ ITINERAIRE : "contraint"
    ALTERNATIVE }o--o{ RESTRICTION : "évaluée selon"
```

## 2. Répartition par service

### 2.1 auth-service (base `auth`)

| Entité | Rôle | Champs clés |
|---|---|---|
| `Entreprise` | Tenant racine (isolation stricte) | id, name, created_at |
| `Utilisateur` | Compte d'accès | id, company_id, email, password_hash, first_name, last_name, role, enabled |
| `Rôle` | Enum ADMIN / DISPATCHER / DRIVER | (enum) |

Contrainte : `(company_id, email)` unique. `companyId` et `role` embarqués dans le JWT.

### 2.2 fleet-service (base `fleet`)

| Entité | Rôle |
|---|---|
| `Véhicule` | Camion (immatriculation, statut, entreprise) |
| `ProfilCamion` | Gabarit : hauteur, largeur, poids, essieux, consommation |
| `Conducteur` | Conducteur (lié à un `Utilisateur` DRIVER) |
| `Affectation` | Conducteur ↔ Véhicule (unicité active) |
| `DispositifGPS` | Boîtier GPS du véhicule |

### 2.3 tracking-service (base `tracking`, time-series)

| Entité | Rôle |
|---|---|
| `Position` | Point GPS horodaté (`Time`, `Long`, `Lat`, vitesse, cap), rattaché à `trip_id` |
| `Point` | Point géographique nommé et réutilisable (`id`, nom, `long`, `lat`, rayon) |
| `Trajet` | Suite de positions d'un véhicule (`idTraj`, `duree`, `distance`, `#PtDep`, `#PtArr`) |
| `Passage` | Classe d'association entre `Trajet` et `Point` avec `heure_passage` |
| `Arrêt` | Arrêt détecté dans un trajet |
| `Zone` | Geofence (polygone, seuil de vigilance) |
| `ÉvénementZone` | Entrée/sortie/immobilisation dans une zone |
| `Alerte` | Alerte générée (règle, sévérité, statut) |

### 2.4 mission-service (base `mission`)

| Entité | Rôle |
|---|---|
| `Client` | Donneur d'ordre (entreprise) |
| `Expédition` | Demande de transport |
| `Mission` | Mission d'un véhicule/conducteur, statut |
| `ArrêtMission` | Arrêt ordonné (chargement/livraison) |
| `Itinéraire` | Itinéraire retenu + justification |
| `Alternative` | Itinéraire comparé (temps, distance, coût, risque) |
| `Recommandation` | Proposition d'optimisation à valider par le dispatcher |
| `PreuveLivraison` | Photo/signature (MinIO) |
| `Audit` | Journal immuable des modifications de mission |

### 2.5 routing-ai-service (base `routing`, Python)

| Entité | Rôle |
|---|---|
| `Restriction` | Restriction routière (OSM ou manuelle, source + date + fraîcheur) |
| `Itinéraire` / `Alternative` (lecture/écriture via API) | Scoring multi-critères explicable |
| `Recommandation` (calcul) | Sortie d'optimisation OR-Tools |

Référentiel géographique partagé (lecture seule) : schéma `gis` (`schools`, `restrictions`, `restrictions_manual`) — cf. `docs/data.md`.

## 3. Règles de cohérence retenues

- Un conducteur : une seule **affectation active** (règle produit).
- Un véhicule en maintenance : aucune mission active.
- Chaque changement de mission → une ligne `Audit`.
- Restrictions : `source` (`osm` / `manuel`) + `extracted_at` / `verified_at` (fraîcheur) ; inconnu ≠ sûr.
- Écoles : facteur de vigilance, jamais interdiction.
- Isolation : toute requête filtre sur `company_id` issu du JWT.

## 4. Flux GPS → trajet → points

Une position GPS est un échantillon continu : `recorded_at`, `lat`, `lon`, vitesse et cap.
Le service regroupe les positions valides d'un même dispositif et d'une même entreprise
en trajets selon l'écart temporel configuré (`TRACKING_TRIP_GAP_MINUTES`).

- La position porte la FK nullable `trip_id` vers `tracking.trips`.
- Un trajet ouvert est prolongé par les positions suivantes ; il est fermé lorsqu'un gap
  dépasse le seuil de segmentation.
- Un `Point` est un lieu métier nommé (dépôt, client, port, agence), pas chaque coordonnée GPS.
- Lorsqu'une position entre dans le rayon d'un point, un `Passage(trip_id, point_id, passed_at)`
  est créé, avec déduplication sur une fenêtre de cinq minutes.
- Le premier point traversé devient `departure_point_id` et le dernier devient
  `arrival_point_id`.
- Les positions historiques peuvent conserver `trip_id = NULL` après migration ; les nouvelles
  positions valides sont rattachées au trajet lorsqu'il est déterminé.

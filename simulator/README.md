# Simulateur GPS — Smart Fleet

Génère des positions de camions virtuels sur les **vraies routes** (moteur de routage Valhalla local, coût camion), pour Casablanca principalement (cas directeur : Derb Omar → EMSI Roudani).

Toutes les données produites sont étiquetées **« simulé »** (`simulated: true`, `source: "simulateur"`) et ne doivent jamais être confondues avec des positions réelles.

## Lancement

```bash
# Dépendances (tests seulement) : pip install -r requirements.txt
python3 -m simulator run          # flux en direct (100 véhicules par défaut)
python3 -m simulator history --weeks 4  # historique multi-semaines pour l'IA (JSONL)
```

Variables d'environnement (voir `.env.example`) : `SIM_VEHICLES`, `SIM_FREQUENCY_SEC`, `SIM_BASE_SPEED_KMH`, `SIM_ANOMALY_*_PCT`, `SIM_HISTORY_WEEKS`, `VALHALLA_URL`, `TRACKING_URL`, `AUTH_URL`, `AUTH_EMAIL`, `AUTH_PASSWORD`.

## Architecture

- `routes.py` : waypoints de Casablanca et construction des itinéraires via Valhalla (coût `truck`).
- `valhalla_client.py` : client HTTP de Valhalla ; en cas d'indisponibilité, retour en ligne droite (toujours étiqueté simulé).
- `traffic.py` : profil horaire de trafic simulé (facteur de vitesse par heure).
- `anomalies.py` : injection déterministe (graine configurée) de déviations, excès de vitesse, arrêts et pertes de signal.
- `generator.py` : génération des flux de positions pour N véhicules.
- `injector.py` : authentification JWT (login) puis injection des positions via l'API Gateway vers tracking-service.

## Tests

```bash
cd simulator
pip install -r requirements.txt
pytest
```
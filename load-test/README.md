# Test de charge — tracking (k6)

Critère de l'Étape 5 : **100 véhicules simulés visibles en direct en moins de 3 secondes**.

## Prérequis

- [k6](https://k6.io) installé (`brew install k6`, `choco install k6`, ou `apt install k6`)
- Simulateur lancé : `make simulate` (100 véhicules, 1 position toutes les 10 s)
- Pile démarrée : `make up`

## Exécution

```bash
k6 run load-test/k6-tracking.js
# Si INTERNAL_TOKEN a été changé dans .env :
INTERNAL_TOKEN="votre_jeton" k6 run load-test/k6-tracking.js
```

## Lecture du résultat

Le test ouvre une connexion WebSocket/STOMP vers `ws://localhost:8080/ws`, s'abonne à `/topic/positions/1` et compte les `deviceId` distincts reçus pendant 3 secondes. Le check `100 véhicules vus en direct en moins de 3 s` doit être **OK** (100 `SIM-xxx` distincts).

## Dépannage

- `connection refused` : la Gateway (8080) n'est pas démarrée → `make up`.
- 0 véhicule reçu : le simulateur n'est pas lancé → `make simulate`, puis vérifier `docker compose -f infra/docker-compose.yml logs -f simulator`.
- `Abonnement WebSocket non autorisé` : l'en-tête `X-Company-Id` ne correspond pas à la destination → vérifier `COMPANY` dans le script.
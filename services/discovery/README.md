# Discovery — Eureka Server

Registre des services du monorepo Smart Fleet.

## Endpoints

- UI Eureka : `http://localhost:8761`
- Actuator santé : `http://localhost:8761/actuator/health`

## Démarrage

```bash
make up            # toute la pile (recommandé)
# ou
cd services/discovery && mvn spring-boot:run  # si Maven est disponible localement
```

## Exécution des tests

```bash
make test
```

## Risques connus à cette étape

Aucun : squelette sans logique métier propre.
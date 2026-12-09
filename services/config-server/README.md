# Config Server

Configuration centralisée pour les microservices (profil natif, fichiers sous `src/main/resources/config`).

## Endpoints

- Config : `http://localhost:8888/{application}/{profile}`
- Actuator santé : `http://localhost:8888/actuator/health`

## Ajouter un service

1. Créer `services/config-server/src/main/resources/config/<nom-du-service>.yml`.
2. L'application cible déclare `spring.cloud.config.import: optional:configserver:http://config-server:8888`.

## Exécution des tests

```bash
make test
```
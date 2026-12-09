# API Gateway

Passerelle d'entrée unique (Spring Cloud Gateway) : routage par découverte Eureka, validation JWT, propagation d'identité, contrôle de rôle.

## Endpoints

- Gateway : `http://localhost:8080`
- Swagger UI : `http://localhost:8080/swagger-ui/index.html`
- Actuator santé : `http://localhost:8080/actuator/health`

## Routes (Étape 3b)

| Route | Service | JWT requis | Remarques |
|---|---|---|---|
| `POST /api/v1/auth/login` | auth-service | non | publique |
| `POST /api/v1/auth/refresh` | auth-service | non | publique |
| `POST /api/v1/auth/forgot-password` | auth-service | non | publique |
| `POST /api/v1/auth/reset-password` | auth-service | non | publique |
| `/api/v1/auth/**` (reste) | auth-service | oui | logout, /me |
| `/api/v1/users/**` | auth-service | oui | écriture : ADMIN |
| `/api/v1/fleet/**` | fleet-service | oui | écriture : ADMIN/DISPATCHER |

## Sécurité

1. **Nettoyage des en-têtes client** : `X-Company-Id`, `X-User-Id`, `X-User-Role`, `X-Internal-Token` sont systématiquement supprimés des requêtes entrantes (`StripClientHeadersFilter`, priorité maximale) — un client ne peut pas usurper l'identité d'une autre entreprise.
2. **Validation JWT** : les routes non publiques exigent `Authorization: Bearer <token>` (signature HMAC + expiration + type `access`) → **401** sinon (`JwtGatewayFilter`).
3. **Propagation d'identité** : après validation, la Gateway pose `X-User-Id`, `X-Company-Id`, `X-User-Role` (depuis les claims du JWT) et `X-Internal-Token` (secret partagé) ; le header `Authorization` n'est pas transmis.
4. **Contrôle de rôle (amont)** : écritures `/api/v1/fleet/**` → ADMIN ou DISPATCHER (sinon **403**) ; écritures `/api/v1/users/**` → ADMIN. Les services appliquent le même contrôle (RBAC côté service).
5. **Anti-contournement** : auth-service et fleet-service n'exposent plus de port (docker-compose) et refusent (**401**) tout appel `/api/v1/**` sans `X-Internal-Token` valide.

## Profil de développement `dev-direct`

Pour appeler un service directement (débogage, sans passer par la Gateway) :

```bash
# Avec Docker Compose (publie un port à la volée)
docker compose -f infra/docker-compose.yml run --rm \
  -e SPRING_PROFILES_ACTIVE=dev-direct -p 8082:8082 fleet-service

# En local
SPRING_PROFILES_ACTIVE=dev-direct mvn -pl services/fleet-service spring-boot:run
```

Le profil `dev-direct` désactive la vérification `X-Internal-Token`
(`smartfleet.security.bypass-internal-token=true`). **Ne jamais activer en production.**

## Exécution des tests

```bash
make test
```
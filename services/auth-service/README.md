# auth-service

Authentification JWT (access + refresh), RBAC (ADMIN/DISPATCHER/DRIVER), multi-entreprise et réinitialisation de mot de passe.

## Endpoints (préfixe `/api/v1/auth`)

| Méthode | Chemin | Public | Rôle requis |
|---|---|---|---|
| `POST` | `/login` | oui | — |
| `POST` | `/refresh` | non | tout authentifié |
| `POST` | `/logout` | non | tout authentifié |
| `POST` | `/forgot-password` | oui | — (jeton émis par e-mail simulé : journalisé par le serveur) |
| `POST` | `/reset-password` | oui | — (jeton à usage unique, expirant, stocké haché) |
| `GET` | `/me` | non | tout authentifié |
| `GET/POST/GET:ID/PUT/DELETE:ID` | `/users` | non | lecture : tout ; écriture : ADMIN |

## Sécurité (Étape 3b)

- Isolation inter-entreprises via `principal.companyId` du JWT (auth-service n'utilise pas `X-Company-Id` pour l'isolation).
- Jeton interne partagé `X-Internal-Token` requis sur `/api/v1/**` (`InternalTokenFilter`) : un service ne fait confiance aux en-têtes d'identité que s'ils viennent de la Gateway.
- Profil `dev-direct` (`SPRING_PROFILES_ACTIVE=dev-direct`) : désactive la vérification `X-Internal-Token` pour appeler le service directement en débogage. **Ne jamais activer en production.**

## Tests

```bash
cd services && mvn -pl auth-service test
```
**Attendu** : `JwtServiceTest`, `AuthServiceTest`, `PasswordResetServiceTest` verts ; `AuthFlowIT` et `PasswordResetIT` (Testcontainers, PostgreSQL) s'exécutent si Docker est disponible.

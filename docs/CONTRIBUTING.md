# Conventions — Smart Fleet

## Messages de commit (Conventional Commits)

Chaque commit est atomique et suit le format :

```
type(scope?): sujet

[corps optionnel]

[pied optionnel]
```

Types autorisés :

- `feat` : nouvelle fonctionnalité
- `fix` : correction de bug
- `docs` : documentation uniquement
- `style` : formatage, points-virgules, espaces (pas de changement de code)
- `refactor` : refactoring sans changement de comportement
- `perf` : amélioration de performance
- `test` : ajout ou correction de tests
- `build` : changements affecting le build ou les dépendances
- `ci` : changements aux fichiers de configuration et scripts CI
- `chore` : tâches de maintenance (ex: mise à jour .gitignore)

Exemples :

```
feat(gateway): ajouter le routage dynamique via Eureka
fix(discovery): corriger le healthcheck Eureka sur le port 8761
chore: ajouter le Dockerfile multi-stage du config-server
```

Langue : français ou anglais, de manière cohérente au sein d'un même message.

## Branches

- `main` : branche de production (soutenance)
- `develop` : branche d'intégration
- `feature/<sujet>` : fonctionnalité
- `fix/<sujet>` : correction

Toute branche doit partir de `develop` et y être réintégrée via PR.

## Qualité

- Tous les services disposent d'un README (lancer, tester, risques).
- Tests : JUnit 5 + Testcontainers (Java), pytest (Python), Vitest + Playwright (frontend).
- Aucun secret en dur : `.env.example` uniquement.
- Licences : inspiration architecturale autorisée, copie de code interdite (vérifier la licence des dépôts de référence, notamment Fleetbase AGPL).

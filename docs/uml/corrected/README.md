# Diagrammes UML corrigés — Smart Fleet

Ces diagrammes appliquent les remarques du professeur :

- `use-case-smart-fleet.puml` contient uniquement les acteurs humains : Administrateur, Gestionnaire de flotte et Conducteur.
- `S'authentifier` est un cas d'utilisation commun inclus par tous les cas métier protégés. Le GPS/Traccar n'est pas représenté comme un acteur.
- `class-smart-fleet.puml` représente le GPS comme une classe technique `DispositifGPS`, reliée à `Vehicule` et `Position`, avec des multiplicités UML explicites.
- `tracking-sequence.puml` montre le vrai flux technique : boîtier GPS/Traccar → API Gateway → Tracking Service → PostGIS → WebSocket → carte.

## Lecture à présenter

1. Un utilisateur se connecte et reçoit un JWT.
2. L'Administrateur ou le Gestionnaire réalise les opérations autorisées.
3. Le boîtier GPS/Traccar envoie les positions au service de tracking ; ce flux technique n'est pas une interaction humaine.
4. Le service valide, déduplique et historise la position dans PostGIS.
5. Le service publie ensuite un événement WebSocket à la carte pour le suivi en temps réel.

Pour générer les images avec PlantUML :

```text
plantuml docs/uml/corrected/use-case-smart-fleet.puml
plantuml docs/uml/corrected/class-smart-fleet.puml
plantuml docs/uml/corrected/tracking-sequence.puml
```

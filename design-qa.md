# Design QA — carte de tracking Smart Fleet

source visual truth path: `C:\Users\ASUS\Downloads\ChatGPT Image Dec 8, 2026, 03_32_31 AM.webp`
implementation screenshot path: non capturée
viewport: non vérifié
source and implementation pixel dimensions: source fournie par l’utilisateur ; implémentation non capturée
state: vue « Suivi GPS », carte live, camion sélectionné

## Findings

- [P1] Comparaison visuelle bloquée. L’accès navigateur local n’était pas disponible dans cette session ; aucun screenshot rendu ne peut donc être comparé avec la référence.

## Open Questions

- Vérifier dans le navigateur l’alignement exact du panneau sombre, la hauteur de la carte, le chargement des tuiles OSM et la sélection d’un camion.

## Implementation Checklist

- [x] Ajouter la vue de tracking inspirée du centre de contrôle.
- [x] Brancher la vue sur la carte Leaflet/OpenStreetMap existante.
- [x] Ajouter filtres d’état, actions, camion sélectionné, conducteur et KPI.
- [x] Vérifier la compilation TypeScript/Vite.
- [ ] Capturer et comparer la vue rendue dans le navigateur.

## Follow-up Polish

- Contrôler les breakpoints tablette/mobile après capture.

final result: blocked

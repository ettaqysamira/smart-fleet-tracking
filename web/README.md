# Smart Fleet - cockpit dispatcher

Le cockpit utilise Leaflet avec les tuiles OpenStreetMap. La carte est une vraie carte interactive : zoom, deplacement, recentrage, popups et marqueurs GPS cliquables.

## Lancer le front

```bash
npm install
copy .env.example .env
npm run dev
```

Par defaut, le front attend :

- REST tracking : `http://localhost:8083`
- WebSocket/STOMP : `ws://localhost:8083/ws`
- entreprise : `1`

Le service de tracking doit etre lance avec le profil de developpement direct si le front appelle directement le port `8083`. Les positions recues par le simulateur restent identifiees comme `simulated: true` dans l'interface.

Pour utiliser la Gateway, remplacez `VITE_TRACKING_API_URL` et `VITE_TRACKING_WS_URL` dans `.env` et fournissez le mecanisme JWT prevu par votre environnement.

## Donnees GPS

Les camions sont positionnes avec leurs coordonnees `lat`/`lon`. Une nouvelle position recue par WebSocket deplace le marqueur sur la vraie carte. Un clic sur un marqueur met a jour le panneau du camion et du conducteur.

## Verifications

```bash
npm run build
npm run lint
```

Les tuiles proviennent d'OpenStreetMap et l'attribution reste visible dans la carte.

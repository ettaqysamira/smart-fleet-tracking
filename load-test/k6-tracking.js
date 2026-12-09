// Test de charge — Smart Fleet (Étape 5)
// Critère : 100 véhicules simulés visibles en direct en moins de 3 secondes.
//
// Prérequis :
//   - k6 installé (https://k6.io — brew install k6 / choco install k6 / apt install k6)
//   - simulateur lancé : make simulate  (100 véhicules, 1 position / 10 s)
//   - tracking-service démarré : make up
//
// Usage :
//   k6 run load-test/k6-tracking.js
//   INTERNAL_TOKEN=... k6 run load-test/k6-tracking.js   # si .env modifié

import ws from 'k6/ws';
import { check } from 'k6';

const WS_URL = 'ws://localhost:8080/ws';
const COMPANY = '1';
const INTERNAL_TOKEN = __ENV.INTERNAL_TOKEN || 'dev_internal_token_min_32_chars_a_changer';

export default function () {
  const params = {
    headers: {
      'X-Company-Id': COMPANY,
      'X-Internal-Token': INTERNAL_TOKEN,
    },
  };

  const seen = new Set();

  ws.connect(WS_URL, params, function (socket) {
    socket.on('open', function () {
      // STOMP : CONNECT puis SUBSCRIBE sur le topic de l'entreprise.
      socket.send('CONNECT\naccept-version:1.2\n\n\u0000');
      socket.send('SUBSCRIBE\nid:sub-0\ndestination:/topic/positions/' + COMPANY + '\n\n\u0000');
    });

    socket.on('message', function (data) {
      try {
        // Corps JSON de la trame STOMP MESSAGE (après le dernier \n\n).
        const body = String(data).split('\n\n').pop().replace(/\u0000$/, '');
        const json = JSON.parse(body);
        if (json.deviceId) {
          seen.add(json.deviceId);
        }
      } catch (e) {
        // Trame STOMP non-JSON (CONNECTED, ERROR…) : ignorée.
      }
    });

    // Laisser tourner 3 s maximum, puis évaluer le critère.
    socket.setTimeout(function () {
      check(seen, {
        '100 véhicules vus en direct en moins de 3 s': (s) => s.size >= 100,
      });
      socket.close();
    }, 3000);
  });
}
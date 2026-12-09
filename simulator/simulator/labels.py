"""Marquage des données produites par le simulateur (jamais confondu avec du réel)."""

SIMULATED = True
SOURCE = "simulateur"
LABEL = "simulé"

# Profil horaire de trafic simulé : heure → facteur de vitesse (1.0 = fluide).
TRAFFIC_PROFILE = {
    0: 1.00, 1: 1.00, 2: 1.00, 3: 1.00, 4: 1.00, 5: 1.00,
    6: 0.65, 7: 0.55, 8: 0.50, 9: 0.60,      # pointe matin
    10: 0.80, 11: 0.80, 12: 0.75, 13: 0.75, 14: 0.80, 15: 0.80, 16: 0.85,
    17: 0.55, 18: 0.50, 19: 0.60, 20: 0.75,  # pointe soir
    21: 0.90, 22: 0.95, 23: 0.95,
}

def traffic_factor(hour: int) -> float:
    return TRAFFIC_PROFILE.get(hour, 0.90)
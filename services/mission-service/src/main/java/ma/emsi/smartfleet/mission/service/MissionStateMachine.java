package ma.emsi.smartfleet.mission.service;

import java.util.Set;

/** Machine à états testée de la mission :
 * BROUILLON → ASSIGNÉE (validation dispatcher) → EN_COURS (démarrage chauffeur)
 * → SUSPENDUE → EN_COURS ; EN_COURS → TERMINÉE (avec preuve de livraison). */
public final class MissionStateMachine {

    private MissionStateMachine() {
    }

    /** Paires (statut_source, statut_cible) autorisées. */
    private static final Set<String> ALLOWED = Set.of(
            "BROUILLON|ASSIGNÉE",
            "ASSIGNÉE|EN_COURS",
            "EN_COURS|SUSPENDUE",
            "SUSPENDUE|EN_COURS",
            "EN_COURS|TERMINÉE");

    public static boolean canTransition(String from, String to) {
        return ALLOWED.contains(from + "|" + to);
    }
}

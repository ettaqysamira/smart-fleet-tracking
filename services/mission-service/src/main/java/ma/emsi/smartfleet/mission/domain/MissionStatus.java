package ma.emsi.smartfleet.mission.domain;

/** Cycle de vie d'une mission (règles produit non négociables). */
public enum MissionStatus {
    BROUILLON,      // saisie en cours, pas encore confiée
    ASSIGNÉE,       // chauffeur + camion affectés, validée par le dispatcher
    EN_COURS,       // démarrée par le chauffeur assigné
    SUSPENDUE,      // interruption temporaire
    TERMINÉE        // preuve de livraison déposée, mission close
}

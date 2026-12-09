package ma.emsi.smartfleet.tracking.domain;

/** État d'une position : VALID ou QUARANTINED (aberrantes / dupliquées). */
public enum PositionStatus {
    VALID,
    QUARANTINED
}
package ma.emsi.smartfleet.fleet.domain;

/** Statut d'un véhicule. Un véhicule MAINTENANCE ne reçoit pas de mission (RG2). */
public enum VehicleStatus {
    ACTIVE,
    MAINTENANCE,
    ARCHIVED
}
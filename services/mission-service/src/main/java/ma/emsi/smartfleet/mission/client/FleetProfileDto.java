package ma.emsi.smartfleet.mission.client;

/** Caractéristiques du véhicule utilisées pour la compatibilité du chargement. */
public record FleetProfileDto(
        Integer maxWeightKg,
        Integer heightCm,
        Integer widthCm,
        Integer lengthCm,
        Integer payloadKg,
        Double consumptionLPer100Km) {
}

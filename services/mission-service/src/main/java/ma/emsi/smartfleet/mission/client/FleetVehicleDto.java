package ma.emsi.smartfleet.mission.client;

/** Données véhicule nécessaires aux contrôles de mission. */
public record FleetVehicleDto(
        Long id,
        Long companyId,
        String registration,
        String status,
        Long profileId) {
}

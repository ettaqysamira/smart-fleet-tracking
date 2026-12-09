package ma.emsi.smartfleet.mission.event;

/** Événements métier publiés sur RabbitMQ. */
public final class MissionEvents {
    private MissionEvents() {
    }

    public record MissionStatusChanged(
            Long missionId,
            Long companyId,
            String previousStatus,
            String currentStatus,
            String actor) {
    }

    public record MissionAssigned(
            Long missionId,
            Long companyId,
            Long driverId,
            Long vehicleId) {
    }

    public record MissionProofUploaded(
            Long missionId,
            Long companyId,
            Long proofId) {
    }

    public record MissionRouteUpdated(
            Long missionId,
            Long companyId,
            String routeId) {
    }
}

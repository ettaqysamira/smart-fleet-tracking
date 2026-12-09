package ma.emsi.smartfleet.fleet.event;

import ma.emsi.smartfleet.fleet.domain.VehicleStatus;

/** Événements publiés par fleet-service (RabbitMQ, exchange topic "fleet.events"). */
public final class FleetEvents {

    private FleetEvents() {
    }

    public record VehicleCreated(Long vehicleId, Long companyId, String registration) {
    }

    public record AssignmentChanged(Long assignmentId, Long companyId,
                                    Long driverId, Long vehicleId, String action) {
    }

    public record VehicleStatusChanged(Long vehicleId, Long companyId, VehicleStatus status) {
    }
}
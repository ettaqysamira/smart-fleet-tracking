package ma.emsi.smartfleet.fleet.web.dto;

import ma.emsi.smartfleet.fleet.domain.Assignment;

import java.time.Instant;

/** Réponse affectation. */
public record AssignmentResponse(
        Long id,
        Long companyId,
        Long driverId,
        Long vehicleId,
        Instant startAt,
        Instant endAt) {

    public static AssignmentResponse from(Assignment a) {
        return new AssignmentResponse(a.getId(), a.getCompanyId(), a.getDriverId(),
                a.getVehicleId(), a.getStartAt(), a.getEndAt());
    }
}
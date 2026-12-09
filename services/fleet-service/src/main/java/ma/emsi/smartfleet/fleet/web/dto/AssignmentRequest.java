package ma.emsi.smartfleet.fleet.web.dto;

import java.time.Instant;

/** Requête d'affectation conducteur ↔ véhicule. */
public record AssignmentRequest(
        Long driverId,
        Long vehicleId,
        Instant startAt,
        Instant endAt) {
}
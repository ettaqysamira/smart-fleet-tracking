package ma.emsi.smartfleet.tracking.web.dto;

import java.time.Instant;

/** Passage horodaté d'un trajet par un point nommé. */
public record PassageResponse(
        Long id,
        Long tripId,
        Long pointId,
        String pointName,
        Instant passedAt) {
}

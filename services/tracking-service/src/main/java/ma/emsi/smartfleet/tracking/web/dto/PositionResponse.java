package ma.emsi.smartfleet.tracking.web.dto;

import ma.emsi.smartfleet.tracking.domain.PositionStatus;

import java.time.Instant;

/** Réponse d'ingestion : statut de la position (VALID / QUARANTINED). */
public record PositionResponse(
        Long id,
        String deviceId,
        Long companyId,
        Long tripId,
        Instant recordedAt,
        PositionStatus status,
        String quarantineReason) {
}

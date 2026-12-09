package ma.emsi.smartfleet.tracking.web.dto;

import ma.emsi.smartfleet.tracking.domain.AlertSeverity;
import ma.emsi.smartfleet.tracking.domain.AlertType;

import java.time.Instant;

/** Réponse d'alerte de suivi. */
public record AlertResponse(
        Long id,
        String deviceId,
        AlertType type,
        AlertSeverity severity,
        String message,
        Instant triggeredAt,
        boolean acknowledged,
        Instant acknowledgedAt,
        Long positionId,
        Long zoneId) {
}
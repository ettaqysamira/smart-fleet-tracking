package ma.emsi.smartfleet.tracking.web.dto;

import java.time.Instant;

/** Réponse d'un trajet segmenté (distance, durée, vitesse moyenne). */
public record TripResponse(
        Long id,
        Long companyId,
        String deviceId,
        Instant startAt,
        Instant endAt,
        Double distanceM,
        Long durationS,
        Double avgSpeedKmh) {
}
package ma.emsi.smartfleet.tracking.web.dto;

import java.time.Instant;

/** Dernière position connue d'un dispositif (affichage "en direct"). */
public record LatestPositionResponse(
        String deviceId,
        Double lat,
        Double lon,
        Double speedKmh,
        Double heading,
        Instant recordedAt,
        boolean simulated,
        String source,
        Long tripId) {
}

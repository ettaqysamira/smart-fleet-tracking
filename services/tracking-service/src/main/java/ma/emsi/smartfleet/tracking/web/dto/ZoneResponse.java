package ma.emsi.smartfleet.tracking.web.dto;

import ma.emsi.smartfleet.tracking.domain.ZoneType;

import java.time.Instant;

/** Réponse de zone de geofencing. */
public record ZoneResponse(
        Long id,
        String name,
        ZoneType type,
        Double centerLat,
        Double centerLon,
        Integer radiusM,
        String polygonWkt,
        Integer minDwellMin,
        Instant createdAt) {
}
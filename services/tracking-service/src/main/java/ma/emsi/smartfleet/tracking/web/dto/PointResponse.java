package ma.emsi.smartfleet.tracking.web.dto;

import java.time.Instant;

/** Point géographique nommé. */
public record PointResponse(
        Long id,
        String name,
        Double lat,
        Double lon,
        Integer radiusM,
        Instant createdAt) {
}

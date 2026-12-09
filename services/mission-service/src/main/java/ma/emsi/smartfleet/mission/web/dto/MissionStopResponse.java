package ma.emsi.smartfleet.mission.web.dto;

import ma.emsi.smartfleet.mission.domain.MissionStop;

import java.time.Instant;

/** Arrêt d'une mission (chargement/livraison). */
public record MissionStopResponse(
        Long id,
        Integer seq,
        MissionStop.Type type,
        String locationName,
        Double lat,
        Double lon,
        String status,
        Instant plannedAt,
        Instant actualAt) {

    public static MissionStopResponse from(MissionStop s) {
        return new MissionStopResponse(s.getId(), s.getSeq(), s.getType(),
                s.getLocationName(), s.getLat(), s.getLon(), s.getStatus().name(),
                s.getPlannedAt(), s.getActualAt());
    }
}

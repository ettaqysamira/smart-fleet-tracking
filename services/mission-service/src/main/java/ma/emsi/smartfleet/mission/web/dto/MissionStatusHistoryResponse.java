package ma.emsi.smartfleet.mission.web.dto;

import ma.emsi.smartfleet.mission.domain.MissionStatusHistory;

import java.time.Instant;

/** Entrée de l'historique des statuts d'une mission. */
public record MissionStatusHistoryResponse(
        Long id,
        Long missionId,
        String fromStatus,
        String toStatus,
        Instant changedAt,
        String changedBy,
        String reason) {

    public static MissionStatusHistoryResponse from(MissionStatusHistory h) {
        return new MissionStatusHistoryResponse(h.getId(), h.getMissionId(),
                h.getFromStatus(), h.getToStatus(), h.getChangedAt(),
                h.getChangedBy(), h.getReason());
    }
}

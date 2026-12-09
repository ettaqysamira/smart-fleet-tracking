package ma.emsi.smartfleet.mission.web.dto;

import ma.emsi.smartfleet.mission.domain.MissionAudit;

import java.time.Instant;

/** Entrée d'audit d'une modification de mission. */
public record MissionAuditResponse(
        Long id,
        Long missionId,
        String action,
        String fieldName,
        String oldValue,
        String newValue,
        Instant changedAt,
        String changedBy,
        String source) {

    public static MissionAuditResponse from(MissionAudit a) {
        return new MissionAuditResponse(a.getId(), a.getMissionId(),
                a.getAction().name(), a.getFieldName(), a.getOldValue(),
                a.getNewValue(), a.getChangedAt(), a.getChangedBy(),
                a.getSource().name());
    }
}

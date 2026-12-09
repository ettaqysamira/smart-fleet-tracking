package ma.emsi.smartfleet.mission.web.dto;

import ma.emsi.smartfleet.mission.domain.ProofOfDelivery;

import java.time.Instant;

/** Réponse preuve de livraison. */
public record ProofResponse(
        Long id,
        Long missionId,
        String signatureName,
        String photoUrl,
        Instant signedAt,
        Instant deliveredAt,
        Double lat,
        Double lon) {

    public static ProofResponse from(ProofOfDelivery p) {
        return new ProofResponse(p.getId(), p.getMissionId(),
                p.getSignatureName(), p.getPhotoUrl(),
                p.getSignedAt(), p.getDeliveredAt(),
                p.getLat(), p.getLon());
    }
}

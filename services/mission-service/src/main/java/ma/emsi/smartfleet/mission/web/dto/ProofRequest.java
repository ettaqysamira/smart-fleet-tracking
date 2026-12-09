package ma.emsi.smartfleet.mission.web.dto;

import java.time.Instant;

/** Requête de dépôt d'une preuve de livraison (signature, photo, horodatage). */
public record ProofRequest(
        String signatureName,
        String signatureData,   // base64
        String photoDataBase64, // optionnel, uploadé vers MinIO
        Instant signedAt,
        Instant deliveredAt,
        Double lat,
        Double lon) {
}

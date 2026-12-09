package ma.emsi.smartfleet.mission.client;

/** Candidat de route retourné par routing-ai-service. */
public record RoutingCandidateDto(
        String routeId,
        Double distanceKm,
        Double durationMin,
        String source,
        boolean simulated,
        boolean compatible,
        String justification) {
}

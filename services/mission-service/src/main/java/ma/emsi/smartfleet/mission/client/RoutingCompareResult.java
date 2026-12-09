package ma.emsi.smartfleet.mission.client;

import java.util.List;

/** Résultat de comparaison des itinéraires. */
public record RoutingCompareResult(List<RoutingCandidateDto> routes) {
}

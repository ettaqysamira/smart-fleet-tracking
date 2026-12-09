package ma.emsi.smartfleet.mission.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Client résilient vers routing-ai-service (recommandations de routes camion). */
@Component
public class RoutingClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String internalToken;

    public RoutingClient(@Value("${routing.service.url}") String baseUrl,
                         @Value("${smartfleet.security.internal-token}") String internalToken) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.internalToken = internalToken;
    }

    /** Corps JSON conforme au schéma Pydantic de routing-ai-service. */
    public record RouteRequest(Map<String, Object> origin, Map<String, Object> destination,
                               Map<String, Object> truck) {
        public static RouteRequest of(double originLat, double originLon,
                                      double destLat, double destLon,
                                      double heightM, double weightT,
                                      double widthM, double lengthM) {
            return new RouteRequest(
                    Map.of("lat", originLat, "lon", originLon),
                    Map.of("lat", destLat, "lon", destLon),
                    Map.of("height_m", heightM, "weight_t", weightT,
                            "width_m", widthM, "length_m", lengthM));
        }
    }

    @CircuitBreaker(name = "routingAi", fallbackMethod = "compareFallback")
    @Retry(name = "routingAi")
    public RoutingCompareResult compare(RouteRequest req) {
        String body = restClient.post()
                .uri("/api/v1/routes/compare")
                .header("X-Internal-Token", internalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(req)
                .retrieve()
                .body(String.class);
        return parse(body);
    }

    private RoutingCompareResult parse(String body) {
        if (body == null || body.isBlank()) {
            return new RoutingCompareResult(List.of());
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            List<RoutingCandidateDto> candidates = new ArrayList<>();
            for (JsonNode node : root.path("routes")) {
                candidates.add(new RoutingCandidateDto(
                        node.path("route_id").asText(null),
                        node.has("distance_km") ? node.get("distance_km").asDouble() : null,
                        node.has("duration_min") ? node.get("duration_min").asDouble() : null,
                        node.path("source").asText(null),
                        node.path("simulated").asBoolean(false),
                        node.path("compatible").asBoolean(true),
                        node.path("justification").asText("")));
            }
            return new RoutingCompareResult(candidates);
        } catch (Exception e) {
            return new RoutingCompareResult(List.of());
        }
    }

    @SuppressWarnings("unused")
    private RoutingCompareResult compareFallback(RouteRequest req, Throwable t) {
        return new RoutingCompareResult(List.of());
    }
}

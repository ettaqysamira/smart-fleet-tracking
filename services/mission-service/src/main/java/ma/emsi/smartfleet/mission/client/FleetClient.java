package ma.emsi.smartfleet.mission.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Optional;

/** Client résilient vers fleet-service (véhicules, profils camion, conducteurs). */
@Component
public class FleetClient {

    private final RestClient restClient;
    private final String internalToken;

    public FleetClient(@Value("${fleet.service.url}") String baseUrl,
                       @Value("${smartfleet.security.internal-token}") String internalToken) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.internalToken = internalToken;
    }

    private void headers(HttpHeaders h, Long companyId) {
        h.set("X-Internal-Token", internalToken);
        h.set("X-Company-Id", String.valueOf(companyId));
    }

    @CircuitBreaker(name = "fleet", fallbackMethod = "vehicleFallback")
    @Retry(name = "fleet")
    public Optional<FleetVehicleDto> getVehicle(Long vehicleId, Long companyId) {
        try {
            FleetVehicleDto dto = restClient.get()
                    .uri("/api/v1/fleet/vehicles/{id}", vehicleId)
                    .headers(h -> headers(h, companyId))
                    .retrieve()
                    .body(FleetVehicleDto.class);
            return Optional.ofNullable(dto);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @SuppressWarnings("unused")
    private Optional<FleetVehicleDto> vehicleFallback(Long vehicleId, Long companyId, Throwable t) {
        return Optional.empty();
    }

    @CircuitBreaker(name = "fleet", fallbackMethod = "driverFallback")
    @Retry(name = "fleet")
    public Optional<FleetDriverDto> getDriver(Long driverId, Long companyId) {
        try {
            FleetDriverDto dto = restClient.get()
                    .uri("/api/v1/fleet/drivers/{id}", driverId)
                    .headers(h -> headers(h, companyId))
                    .retrieve()
                    .body(FleetDriverDto.class);
            return Optional.ofNullable(dto);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @SuppressWarnings("unused")
    private Optional<FleetDriverDto> driverFallback(Long driverId, Long companyId, Throwable t) {
        return Optional.empty();
    }

    @CircuitBreaker(name = "fleet", fallbackMethod = "profileFallback")
    @Retry(name = "fleet")
    public Optional<FleetProfileDto> getProfile(Long profileId, Long companyId) {
        try {
            FleetProfileDto dto = restClient.get()
                    .uri("/api/v1/fleet/profiles/{id}", profileId)
                    .headers(h -> headers(h, companyId))
                    .retrieve()
                    .body(FleetProfileDto.class);
            return Optional.ofNullable(dto);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @SuppressWarnings("unused")
    private Optional<FleetProfileDto> profileFallback(Long profileId, Long companyId, Throwable t) {
        return Optional.empty();
    }
}

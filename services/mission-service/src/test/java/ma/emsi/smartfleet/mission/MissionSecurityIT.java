package ma.emsi.smartfleet.mission;

import ma.emsi.smartfleet.mission.service.MissionService.CreateMissionRequest;
import ma.emsi.smartfleet.mission.service.MissionService.StopRequest;
import ma.emsi.smartfleet.mission.web.dto.MissionResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test d'intégration Testcontainers (PostgreSQL) du scénario bout-en-bout :
 * créer une mission (BROUILLON), la valider (dispatcher), la démarrer (chauffeur
 * assigné), déposer une preuve de livraison (MinIO mocké), la clôturer
 * (TERMINÉE). Vérifie aussi l'isolation inter-entreprises.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.flyway.enabled=true",
                "eureka.client.enabled=false",
                "spring.cloud.config.enabled=false",
                "smartfleet.security.internal-token=test-internal-token"
        })
class MissionSecurityIT {

    private static final String INTERNAL = "test-internal-token";

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @MockBean
    private ma.emsi.smartfleet.mission.client.FleetClient fleetClient;

    @MockBean
    private ma.emsi.smartfleet.mission.client.RoutingClient routingClient;

    @MockBean
    private ma.emsi.smartfleet.mission.service.MinioService minioService;

    @MockBean
    private ma.emsi.smartfleet.mission.event.MissionEventPublisher eventPublisher;

    @Autowired
    private TestRestTemplate rest;

    private HttpHeaders headers(Long userId, String role, Long companyId) {
        HttpHeaders h = new HttpHeaders();
        h.set("X-Internal-Token", INTERNAL);
        h.set("X-Company-Id", String.valueOf(companyId));
        h.set("X-User-Id", String.valueOf(userId));
        h.set("X-User-Role", role);
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    @SuppressWarnings("unchecked")
    @Test
    void creerEtExecuterUneMissionBoutEnBout() {
        // Le véhicule 1 (ACME) est ACTIVE, le conducteur 1 lui est affecté.
        var active = new ma.emsi.smartfleet.mission.client.FleetVehicleDto(1L, 1L, "12345 AB 20", "ACTIVE", 1L);
        var profile = new ma.emsi.smartfleet.mission.client.FleetProfileDto(40000, 400, 255, 1650, 26000, 32.5);
        var driver = new ma.emsi.smartfleet.mission.client.FleetDriverDto(1L);
        when(fleetClient.getVehicle(1L, 1L)).thenReturn(java.util.Optional.of(active));
        when(fleetClient.getProfile(1L, 1L)).thenReturn(java.util.Optional.of(profile));
        when(fleetClient.getDriver(1L, 1L)).thenReturn(java.util.Optional.of(driver));
        when(fleetClient.getVehicle(anyLong(), anyLong())).thenReturn(java.util.Optional.of(active));
        when(minioService.upload(any(byte[].class), any(String.class), any(String.class)))
                .thenAnswer(inv -> inv.getArgument(1));
        when(minioService.objectUrl(any(String.class)))
                .thenAnswer(inv -> "http://minio:9000/proofs-of-delivery/" + inv.getArgument(1));

        // 1. Création (dispatcher ADMIN, entreprise 1) → BROUILLON.
        CreateMissionRequest req = new CreateMissionRequest(
                "MIS-E2E-1", null, 1L, 1L,
                "Derb Omar", 33.6285, -7.6050,
                "EMSI Roudani", 33.5690, -7.5850,
                "Ciment en vrac", 24000,
                List.of(new StopRequest(1, ma.emsi.smartfleet.mission.domain.MissionStop.Type.CHARGEUR,
                        "Derb Omar", 33.6285, -7.6050, Instant.parse("2025-06-01T06:00:00Z")),
                        new StopRequest(2, ma.emsi.smartfleet.mission.domain.MissionStop.Type.LIVRAISON,
                                "EMSI Roudani", 33.5690, -7.5850, Instant.parse("2025-06-01T10:00:00Z"))));

        ResponseEntity<String> create = rest.exchange("/api/v1/missions", HttpMethod.POST,
                new HttpEntity<>(req, headers(100L, "ADMIN", 1L)), String.class);
        assertThat(create.getStatusCode().is2xxSuccessful()).isTrue();
        Long missionId = extractId(create.getBody());
        assertThat(missionId).isNotNull();

        // 2. Validation du dispatcher → ASSIGNÉE (publication).
        ResponseEntity<String> validate = rest.exchange(
                "/api/v1/missions/" + missionId + "/validate", HttpMethod.POST,
                new HttpEntity<>(headers(100L, "ADMIN", 1L)), String.class);
        assertThat(validate.getStatusCode().is2xxSuccessful()).isTrue();

        // 3. Démarrage par le chauffeur assigné (userId = driverId = 1) → EN_COURS.
        ResponseEntity<String> start = rest.exchange(
                "/api/v1/missions/" + missionId + "/start", HttpMethod.POST,
                new HttpEntity<>(headers(1L, "DRIVER", 1L)), String.class);
        assertThat(start.getStatusCode().is2xxSuccessful()).isTrue();

        // 4. Preuve de livraison → upload photo signée.
        ResponseEntity<String> proof = rest.exchange(
                "/api/v1/missions/" + missionId + "/proof", HttpMethod.POST,
                new HttpEntity<>(Map.of("signatureName", "Réceptionnaire",
                        "photoDataBase64", "dGVzdA==",
                        "signedAt", "2025-06-01T10:30:00Z",
                        "deliveredAt", "2025-06-01T10:30:00Z",
                        "lat", 33.5690, "lon", -7.5850),
                        headers(1L, "DRIVER", 1L)), String.class);
        assertThat(proof.getStatusCode().is2xxSuccessful()).isTrue();

        // 5. Clôture par le chauffeur → TERMINÉE.
        ResponseEntity<String> complete = rest.exchange(
                "/api/v1/missions/" + missionId + "/complete", HttpMethod.POST,
                new HttpEntity<>(headers(1L, "DRIVER", 1L)), String.class);
        assertThat(complete.getStatusCode().is2xxSuccessful()).isTrue();

        // 6. Historique des statuts présent.
        ResponseEntity<String> history = rest.exchange(
                "/api/v1/missions/" + missionId + "/history", HttpMethod.GET,
                new HttpEntity<>(headers(100L, "ADMIN", 1L)), String.class);
        assertThat(history.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(history.getBody()).contains("EN_COURS").contains("TERMINÉE");

        // 7. Isolation : l'entreprise 2 ne voit pas la mission de l'entreprise 1.
        ResponseEntity<String> getOther = rest.exchange(
                "/api/v1/missions/" + missionId, HttpMethod.GET,
                new HttpEntity<>(headers(100L, "ADMIN", 2L)), String.class);
        assertThat(getOther.getStatusCode()).isEqualTo(org.springframework.http.HttpStatus.NOT_FOUND);
    }

    @SuppressWarnings("unchecked")
    private Long extractId(String body) {
        try {
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var node = mapper.readTree(body);
            return node.path("id").asLong();
        } catch (Exception e) {
            return null;
        }
    }
}

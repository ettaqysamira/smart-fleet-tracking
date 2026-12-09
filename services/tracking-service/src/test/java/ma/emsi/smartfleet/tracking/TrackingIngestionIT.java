package ma.emsi.smartfleet.tracking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.repository.AlertRepository;
import ma.emsi.smartfleet.tracking.repository.ZoneEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests d'intégration Testcontainers (PostGIS) de l'ingestion tracking :
 * validation / quarantaine / isolation inter-entreprises / geofencing / alertes.
 * Non exécuté sans Docker.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.flyway.enabled=true",
                "eureka.client.enabled=false",
                "spring.cloud.config.enabled=false",
                "smartfleet.security.internal-token=test-internal-token"
        })
class TrackingIngestionIT {

    private static final String INTERNAL = "test-internal-token";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgis/postgis:16-3.4");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @MockBean
    private SimpMessagingTemplate messaging; // évite le broker STOMP en test

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private AlertRepository alerts;

    @Autowired
    private ZoneEventRepository zoneEvents;

    private HttpHeaders headers(String companyId, String role) {
        HttpHeaders h = new HttpHeaders();
        h.set("X-Internal-Token", INTERNAL);
        h.set("X-Company-Id", companyId);
        h.set("X-User-Role", role);
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private String positionBody(String deviceId, double lat, double lon, double speed,
                                String recordedAt) {
        return "{\"deviceId\":\"" + deviceId + "\",\"lat\":" + lat + ",\"lon\":" + lon
                + ",\"speedKmh\":" + speed + ",\"heading\":90.0,\"recordedAt\":\"" + recordedAt
                + "\",\"source\":\"gps\",\"simulated\":false}";
    }

    @Test
    void positionValidePuisLectureDernierePosition() throws Exception {
        ResponseEntity<String> created = rest.exchange("/api/v1/tracking/positions", HttpMethod.POST,
                new HttpEntity<>(positionBody("D1", 33.6285, -7.6050, 40.0, "2025-06-01T08:00:00Z"),
                        headers("1", "DRIVER")), String.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode body = MAPPER.readTree(created.getBody());
        assertThat(body.get("status").asText()).isEqualTo("VALID");

        ResponseEntity<String> latest = rest.exchange("/api/v1/tracking/devices/D1/latest", HttpMethod.GET,
                new HttpEntity<>(headers("1", "DRIVER")), String.class);
        assertThat(latest.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(MAPPER.readTree(latest.getBody()).get("lat").asDouble()).isEqualTo(33.6285);
    }

    @Test
    void vitesseAberranteQuarantaine() throws Exception {
        ResponseEntity<String> res = rest.exchange("/api/v1/tracking/positions", HttpMethod.POST,
                new HttpEntity<>(positionBody("D2", 33.6285, -7.6050, 250.0, "2025-06-01T08:00:00Z"),
                        headers("1", "DRIVER")), String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(MAPPER.readTree(res.getBody()).get("status").asText()).isEqualTo("QUARANTINED");
    }

    @Test
    void doublonQuarantaine() throws Exception {
        rest.exchange("/api/v1/tracking/positions", HttpMethod.POST,
                new HttpEntity<>(positionBody("D3", 33.6285, -7.6050, 40.0, "2025-06-01T08:00:00Z"),
                        headers("1", "DRIVER")), String.class);
        ResponseEntity<String> dup = rest.exchange("/api/v1/tracking/positions", HttpMethod.POST,
                new HttpEntity<>(positionBody("D3", 33.6285, -7.6050, 40.0, "2025-06-01T08:00:00Z"),
                        headers("1", "DRIVER")), String.class);
        assertThat(dup.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(MAPPER.readTree(dup.getBody()).get("quarantineReason").asText()).contains("Doublon");
    }

    @Test
    void timestampFuturRefuse() {
        ResponseEntity<String> res = rest.exchange("/api/v1/tracking/positions", HttpMethod.POST,
                new HttpEntity<>(positionBody("D4", 33.6285, -7.6050, 40.0,
                        Instant.now().plusSeconds(600).toString()), headers("1", "DRIVER")), String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void isolationInterEntreprises() {
        rest.exchange("/api/v1/tracking/positions", HttpMethod.POST,
                new HttpEntity<>(positionBody("D5", 33.6285, -7.6050, 40.0, "2025-06-01T08:00:00Z"),
                        headers("1", "DRIVER")), String.class);

        ResponseEntity<String> other = rest.exchange("/api/v1/tracking/devices/D5/latest", HttpMethod.GET,
                new HttpEntity<>(headers("2", "DRIVER")), String.class);
        assertThat(other.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void sansHeaderXCompanyIdEstRejete() {
        HttpHeaders h = headers("1", "DRIVER");
        h.remove("X-Company-Id");
        ResponseEntity<String> res = rest.exchange("/api/v1/tracking/devices/D1/latest", HttpMethod.GET,
                new HttpEntity<>(h), String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void geofencingCercleGenereZoneEventEtAlerte() {
        // Zone cercle de 1 km autour de Derb Omar.
        rest.exchange("/api/v1/tracking/zones", HttpMethod.POST,
                new HttpEntity<>("{\"name\":\"Derb Omar\",\"type\":\"CIRCLE\",\"centerLat\":33.6285,"
                        + "\"centerLon\":-7.6050,\"radiusM\":1000,\"minDwellMin\":10}",
                        headers("1", "ADMIN")), String.class);

        // Position à l'intérieur → ENTRY + alerte ZONE_ENTRY.
        rest.exchange("/api/v1/tracking/positions", HttpMethod.POST,
                new HttpEntity<>(positionBody("D6", 33.6290, -7.6055, 30.0, "2025-06-01T08:00:00Z"),
                        headers("1", "DRIVER")), String.class);

        assertThat(zoneEvents.findByDeviceIdOrderByOccurredAtDesc("D6")).isNotEmpty();
        List<ma.emsi.smartfleet.tracking.domain.Alert> zoneAlerts = alerts
                .findByDeviceIdAndTypeAndTriggeredAtAfterOrderByTriggeredAtDesc(
                        "D6", AlertType.ZONE_ENTRY, Instant.now().minusSeconds(60));
        assertThat(zoneAlerts).isNotEmpty();
    }

    @Test
    void creationZoneRoleDriverRefuse() {
        ResponseEntity<String> res = rest.exchange("/api/v1/tracking/zones", HttpMethod.POST,
                new HttpEntity<>("{\"name\":\"X\",\"type\":\"CIRCLE\",\"centerLat\":33.6,\"centerLon\":-7.6,"
                        + "\"radiusM\":100,\"minDwellMin\":10}", headers("1", "DRIVER")), String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
package ma.emsi.smartfleet.fleet;

import ma.emsi.smartfleet.fleet.event.FleetEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests d'intégration Testcontainers (PostgreSQL) de la sécurité de fleet-service :
 * - appel direct sans X-Internal-Token → 401 ;
 * - en-tête X-Company-Id falsifié par un client → l'entreprise A ne voit pas les
 *   véhicules de l'entreprise B (isolation stricte) ;
 * - écriture avec rôle DRIVER → 403 (RBAC côté service).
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
class FleetSecurityIT {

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
    private FleetEventPublisher events; // évite toute dépendance RabbitMQ

    @Autowired
    private TestRestTemplate rest;

    private HttpHeaders baseHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.set("X-Internal-Token", INTERNAL);
        h.set("X-Company-Id", "1");
        h.set("X-User-Role", "ADMIN");
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private String vehicleBody(String registration) {
        return "{\"registration\":\"" + registration + "\",\"brand\":\"Volvo\",\"model\":\"FH\",\"year\":2022}";
    }

    @Test
    void appelDirectSansJetonInterneEstRejete() {
        HttpHeaders h = new HttpHeaders();
        h.set("X-Company-Id", "1");
        h.set("X-User-Role", "ADMIN");
        h.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> resp = rest.exchange("/api/v1/fleet/vehicles", HttpMethod.POST,
                new HttpEntity<>(vehicleBody("IT-SANS-JETON"), h), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void avecJetonInterneEtRoleAdminCreationOK() {
        ResponseEntity<String> resp = rest.exchange("/api/v1/fleet/vehicles", HttpMethod.POST,
                new HttpEntity<>(vehicleBody("IT-ADMIN-1"), baseHeaders()), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void enTeteXCompanyIdFalsifieNeFuitPasLesAutresEntreprises() {
        HttpHeaders h = baseHeaders();
        h.set("X-Company-Id", "999"); // tentative d'usurpation d'une autre entreprise

        ResponseEntity<String> resp = rest.exchange("/api/v1/fleet/vehicles", HttpMethod.GET,
                new HttpEntity<>(h), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).contains("[]"); // aucun véhicule d'une autre entreprise
    }

    @Test
    void ecritureAvecRoleDriverEstRefusee() {
        HttpHeaders h = baseHeaders();
        h.set("X-User-Role", "DRIVER");

        ResponseEntity<String> resp = rest.exchange("/api/v1/fleet/vehicles", HttpMethod.POST,
                new HttpEntity<>(vehicleBody("IT-DRIVER-1"), h), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void sansHeaderXCompanyIdEstRejete() {
        HttpHeaders h = baseHeaders();
        h.remove("X-Company-Id");

        ResponseEntity<String> resp = rest.exchange("/api/v1/fleet/vehicles", HttpMethod.GET,
                new HttpEntity<>(h), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}